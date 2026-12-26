package com.addf.backend.armature.capability;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import com.addf.backend.armature.agent.GadgetLibrary;
import com.addf.backend.armature.identity.AccessPolicy;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Permission;
import com.addf.backend.armature.identity.ProtectedResource;
import com.addf.backend.armature.lifecycle.TransitionNotAllowedException;
import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.NotPermittedException;
import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;
import com.addf.backend.armature.problem.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The capabilities Armature knows, and the one place that changes them (SPEC-INC-06, 06a): it registers a
 * manifest only after {@link ManifestValidator} and the {@code engines} check pass, moves capabilities through
 * {@link CapabilityLifecycle}, and tells listeners with {@link CapabilityStateChanged}. Reading is open to
 * everyone signed in, since contributions are for everyone; every change needs {@code capability:manage}, a
 * platform permission (Capability Admin, Platform Admin).
 */
@Service
public class CapabilityRegistry {

    /** The resource type {@link AccessPolicy} is asked about. */
    public static final String RESOURCE_TYPE = "Capability";

    private final CapabilityRepository repository;
    private final CapabilityLifecycle lifecycle;
    private final ManifestValidator validator;
    private final AccessPolicy access;
    private final JsonMapper json;
    private final ApplicationEventPublisher events;
    private final SemanticVersion engine;
    private final ActivationCheck check;
    private final GadgetLibrary library;
    private final McpDiscovery discovery;
    private final Clock clock = Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));

    public CapabilityRegistry(CapabilityRepository repository, CapabilityLifecycle lifecycle, ManifestValidator validator,
            AccessPolicy access, JsonMapper json, ApplicationEventPublisher events,
            @Value("${armature.capability.engine-version:1.3.0}") String engineVersion, ActivationCheck check,
            GadgetLibrary library, McpDiscovery discovery) {
        this.discovery = discovery;
        this.check = check;
        this.library = library;
        this.repository = repository;
        this.lifecycle = lifecycle;
        this.validator = validator;
        this.access = access;
        this.json = json;
        this.events = events;
        this.engine = SemanticVersion.parse(engineVersion)
                .orElseThrow(() -> new IllegalStateException("armature.capability.engine-version is not a semantic version"));
    }

    /** This platform's contract version, which every manifest's {@code engines.armature} must include. */
    public SemanticVersion engineVersion() {
        return engine;
    }

    // Reading ------------------------------------------------------------------------------------------

    /** Every capability, in any state, by id. */
    public List<Capability> capabilities() {
        return repository.findAll();
    }

    public Optional<Capability> find(String id) {
        return repository.findById(id);
    }

    /** One capability, for anyone signed in. */
    public Capability capability(String id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("capability", id));
    }

    /** Whether this person may register, change, and remove capabilities. */
    public boolean mayManage(Actor actor) {
        return access.permits(actor, Permission.CAPABILITY_MANAGE,
                new ProtectedResource(RESOURCE_TYPE, "platform", actor.organizationId(), null, null));
    }

    // Registering ---------------------------------------------------------------------------------------

    /** Registers a manifest sent over HTTP; its help pages must be inline. */
    public Capability register(Actor actor, JsonNode document) {
        requireManage(actor, document.path("id").asString(""));
        return install(document, false);
    }

    /**
     * Registers a manifest as the platform, with no person behind it: for capabilities that ship with a
     * deployment, such as the demo's (06b).
     *
     * @param fromFolder whether it was read from a capability folder, where help pages may be paths that the
     *        reader has already inlined
     */
    public Capability install(JsonNode registered, boolean fromFolder) {
        Checked checked = checked(registered, fromFolder);
        CapabilityManifest manifest = checked.manifest();
        JsonNode document = checked.document();
        if (repository.findById(manifest.id()).isPresent()) {
            throw new ProblemException(ProblemType.CAPABILITY_ALREADY_REGISTERED, "A capability named '" + manifest.id()
                    + "' is already registered. Upgrade it with a newer version instead.", List.of(),
                    Map.of("capability", CapabilityRepresentations.href(manifest.id())));
        }
        Instant now = clock.instant();
        Capability discovered = Capability.discovered(manifest, document, lifecycle.initialState(), now);
        Capability validated = discovered.transitioned(lifecycle.fire(discovered.state(), CapabilityEvent.VALIDATE), now);
        Capability installed = validated.transitioned(lifecycle.fire(validated.state(), CapabilityEvent.INSTALL), now);
        // Saved once: DISCOVERED and VALIDATED pass in this one call (decision 5). Version counts saved changes.
        Capability saved = repository.save(new Capability(installed.id(), installed.manifest(), installed.document(),
                installed.state(), null, installed.configuration(), 1, now, now));
        events.publishEvent(new CapabilityStateChanged(saved.id(), null, saved.state().name()));
        return saved;
    }

    /** A newer manifest for a registered capability: checked again, then {@code INACTIVE} unless {@code DISABLED}. */
    public Capability upgrade(Actor actor, String id, JsonNode document) {
        requireManage(actor, id);
        return upgradeAsPlatform(id, document, false);
    }

    /** {@link #upgrade} with no person behind it, for capabilities that ship with a deployment. */
    public Capability upgradeAsPlatform(String id, JsonNode registered, boolean fromFolder) {
        Capability current = capability(id);
        Checked checked = checked(registered, fromFolder);
        CapabilityManifest newer = checked.manifest();
        JsonNode document = checked.document();
        if (!newer.id().equals(id)) {
            throw new ManifestInvalidException(List.of(new FieldProblem("/id", "must stay '" + id + "'.")));
        }
        CapabilityState next = current.state() instanceof CapabilityState.Disabled ? current.state()
                : new CapabilityState.Inactive();
        Capability upgraded = repository.save(current.upgraded(newer, document, next, clock.instant()));
        events.publishEvent(new CapabilityStateChanged(id, current.state().name(), next.name()));
        return upgraded;
    }

    /** Forgets a capability that is not working ({@code INACTIVE}, {@code FAILED}, or {@code DISABLED}). */
    public void unregister(Actor actor, String id) {
        requireManage(actor, id);
        Capability current = capability(id);
        if (!mayUnregister(current)) {
            throw new TransitionNotAllowedException(current.state().name(), "UNREGISTER");
        }
        repository.delete(id);
        events.publishEvent(new CapabilityStateChanged(id, current.state().name(), null));
    }

    /** Whether a capability in this state may be unregistered: not while it is activating or active. */
    public static boolean mayUnregister(Capability capability) {
        return !(capability.state() instanceof CapabilityState.Activating || capability.state() instanceof CapabilityState.Active);
    }

    // Settings ---------------------------------------------------------------------------------------------

    /** A capability's settings, for those who may manage it. */
    public Capability settings(Actor actor, String id) {
        requireManage(actor, id);
        return capability(id);
    }

    /** Changes settings with a merge patch, each value checked against its declared property (06c). */
    public Capability configure(Actor actor, String id, Map<String, Object> patch) {
        requireManage(actor, id);
        Capability current = capability(id);
        Capability configured = repository.save(current.configured(CapabilitySettings.patched(current, patch),
                clock.instant()));
        events.publishEvent(new CapabilityStateChanged(id, current.state().name(), configured.state().name()));
        return configured;
    }

    // Lifecycle -------------------------------------------------------------------------------------------

    public Capability activate(Actor actor, String id) {
        requireManage(actor, id);
        return activate(capability(id), CapabilityEvent.ACTIVATE);
    }

    public Capability retry(Actor actor, String id) {
        requireManage(actor, id);
        return activate(capability(id), CapabilityEvent.RETRY);
    }

    public Capability disable(Actor actor, String id) {
        requireManage(actor, id);
        return transition(capability(id), CapabilityEvent.DISABLE);
    }

    public Capability enable(Actor actor, String id) {
        requireManage(actor, id);
        return transition(capability(id), CapabilityEvent.ENABLE);
    }

    /**
     * Activates a capability on an activation event or a first use, as the platform: {@code ACTIVATING}, then
     * {@code ACTIVE}. One that is already active, or not in a state that activates, is left as it is.
     */
    public Capability activateIfInactive(String id) {
        Capability current = capability(id);
        if (!current.state().allowedEvents().contains(CapabilityEvent.ACTIVATE)) {
            return current;
        }
        return activate(current, CapabilityEvent.ACTIVATE);
    }

    /**
     * {@code ACTIVATING}, then the checks (decision 7): every dependency activated and {@code ACTIVE}, every
     * endpoint's health path answering. Then {@code ACTIVE}, or {@code FAILED} with the first reason. When
     * another activation of the same capability won the race to {@code ACTIVATING}, this one leaves it to that.
     */
    private Capability activate(Capability current, CapabilityEvent start) {
        Capability activating;
        try {
            activating = transition(current, start);
        } catch (CapabilityChangedException raced) {
            return capability(current.id());
        }
        Optional<CapabilityFailure> failure = dependencies(activating.manifest())
                .or(() -> check.endpoints(activating.manifest()))
                .or(() -> check.mcpServers(activating.manifest()))
                .or(() -> check.agents(activating.manifest()));
        if (failure.isEmpty()) {
            return transition(activating, CapabilityEvent.SUCCEED);
        }
        Capability failed = repository.save(activating.failed(lifecycle.fire(activating.state(), CapabilityEvent.FAIL),
                failure.get(), clock.instant()));
        events.publishEvent(new CapabilityStateChanged(failed.id(), activating.state().name(), failed.state().name()));
        return failed;
    }

    private Optional<CapabilityFailure> dependencies(CapabilityManifest manifest) {
        for (String dependency : manifest.capabilityDependencies()) {
            String why = find(dependency).map(found -> {
                Capability activated = activateIfInactive(dependency);
                return activated.state() instanceof CapabilityState.Active ? null : "is " + activated.state().name();
            }).orElse("is not registered");
            if (why != null) {
                return Optional.of(new CapabilityFailure(ProblemType.CAPABILITY_UNAVAILABLE.slug(),
                        ProblemType.CAPABILITY_UNAVAILABLE.title(),
                        "It needs the capability '" + dependency + "', which " + why + "."));
            }
        }
        return Optional.empty();
    }

    private Capability transition(Capability current, CapabilityEvent event) {
        Capability next = repository.save(current.transitioned(lifecycle.fire(current.state(), event), clock.instant()));
        events.publishEvent(new CapabilityStateChanged(next.id(), current.state().name(), next.state().name()));
        return next;
    }

    // Checks ----------------------------------------------------------------------------------------------

    /** A manifest that passed every check, and the document it was read from (expanded, when it was short). */
    private record Checked(CapabilityManifest manifest, JsonNode document) {
    }

    /**
     * Every check, in order: a short manifest's own members, then its expansion from its MCP server (SPEC-INC-07,
     * decision 2), then the whole manifest, the {@code engines} range, and conflicts with other capabilities.
     */
    private Checked checked(JsonNode registered, boolean fromFolder) {
        JsonNode document = registered;
        if (ManifestValidator.isShort(registered)) {
            List<FieldProblem> problems = validator.shortProblems(registered);
            if (!problems.isEmpty()) {
                throw new ManifestInvalidException(problems);
            }
            document = discovery.expand(registered, engine);
        }
        List<FieldProblem> problems = validator.problems(document, fromFolder);
        if (!problems.isEmpty()) {
            throw new ManifestInvalidException(problems);
        }
        CapabilityManifest manifest = json.treeToValue(document, CapabilityManifest.class);
        SemverRange range = SemverRange.parse(manifest.engines().armature()).orElseThrow();
        if (!range.includes(engine)) {
            throw new CapabilityIncompatibleException(manifest.id(), range.toString(), engine);
        }
        List<FieldProblem> conflicts = conflicts(manifest);
        if (!conflicts.isEmpty()) {
            throw new ManifestInvalidException(conflicts);
        }
        return new Checked(manifest, document);
    }

    /**
     * What the manifest would contribute that something else already does (SPEC-INC-06, 06b): an endpoint,
     * data source, gadget type, or tool prefix (SPEC-INC-07, 07b) another capability contributes, a gadget type
     * named like a built in one, and a gadget built on a type that is not built in. Refused here, so nothing is
     * ever shadowed silently.
     */
    private List<FieldProblem> conflicts(CapabilityManifest manifest) {
        List<FieldProblem> problems = new ArrayList<>();
        CapabilityManifest.Contributes contributes = manifest.contributes();
        for (Capability other : repository.findAll()) {
            if (other.id().equals(manifest.id())) {
                continue;
            }
            CapabilityManifest.Contributes theirs = other.manifest().contributes();
            taken(problems, "endpoints", "id", ids(contributes.endpoints(), CapabilityManifest.Endpoint::id),
                    ids(theirs.endpoints(), CapabilityManifest.Endpoint::id), other.id());
            taken(problems, "dataSources", "id", ids(contributes.dataSources(), CapabilityManifest.DataSource::id),
                    ids(theirs.dataSources(), CapabilityManifest.DataSource::id), other.id());
            taken(problems, "gadgets", "@type", ids(contributes.gadgets(), CapabilityManifest.Gadget::type),
                    ids(theirs.gadgets(), CapabilityManifest.Gadget::type), other.id());
            taken(problems, "events", "type", ids(contributes.events(), CapabilityManifest.Event::type),
                    ids(theirs.events(), CapabilityManifest.Event::type), other.id());
            taken(problems, "tools", "prefix", ids(contributes.tools(), filter -> filter.effectivePrefix(manifest.id())),
                    ids(theirs.tools(), filter -> filter.effectivePrefix(other.id())), other.id());
        }
        for (int i = 0; i < contributes.gadgets().size(); i++) {
            CapabilityManifest.Gadget gadget = contributes.gadgets().get(i);
            if (library.isBuiltIn(gadget.type())) {
                problems.add(new FieldProblem("/contributes/gadgets/" + i + "/@type", "is a built in gadget type; give "
                        + "the contributed one a name of its own."));
            }
            if (gadget.app() == null && !library.isBuiltIn(gadget.baseType())) {
                problems.add(new FieldProblem("/contributes/gadgets/" + i + "/@baseType", "is not a built in gadget "
                        + "type, such as TableComponent or StatisticComponent."));
            }
        }
        return problems;
    }

    private static void taken(List<FieldProblem> problems, String point, String member, List<String> ours,
            List<String> theirs, String otherId) {
        for (int i = 0; i < ours.size(); i++) {
            if (theirs.contains(ours.get(i))) {
                problems.add(new FieldProblem("/contributes/" + point + "/" + i + "/" + ManifestValidator.escape(member),
                        "is already contributed by the capability '" + otherId + "'."));
            }
        }
    }

    private static <T> List<String> ids(List<T> items, Function<T, String> id) {
        return items.stream().map(id).toList();
    }

    private void requireManage(Actor actor, String id) {
        if (!mayManage(actor)) {
            throw new NotPermittedException("This needs the 'capability:manage' permission, which you do not have. "
                    + "Ask a Capability Admin to register or change capability '" + id + "'.");
        }
    }
}
