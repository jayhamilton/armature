package com.addf.backend.armature.capability;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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
    private final Clock clock = Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));

    public CapabilityRegistry(CapabilityRepository repository, CapabilityLifecycle lifecycle, ManifestValidator validator,
            AccessPolicy access, JsonMapper json, ApplicationEventPublisher events,
            @Value("${armature.capability.engine-version:1.0.0}") String engineVersion) {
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
    public Capability install(JsonNode document, boolean fromFolder) {
        CapabilityManifest manifest = checked(document, fromFolder);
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
    public Capability upgradeAsPlatform(String id, JsonNode document, boolean fromFolder) {
        Capability current = capability(id);
        CapabilityManifest newer = checked(document, fromFolder);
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

    private Capability activate(Capability current, CapabilityEvent start) {
        Capability activating = transition(current, start);
        return transition(activating, CapabilityEvent.SUCCEED);
    }

    private Capability transition(Capability current, CapabilityEvent event) {
        Capability next = repository.save(current.transitioned(lifecycle.fire(current.state(), event), clock.instant()));
        events.publishEvent(new CapabilityStateChanged(next.id(), current.state().name(), next.state().name()));
        return next;
    }

    // Checks ----------------------------------------------------------------------------------------------

    private CapabilityManifest checked(JsonNode document, boolean fromFolder) {
        List<FieldProblem> problems = validator.problems(document, fromFolder);
        if (!problems.isEmpty()) {
            throw new ManifestInvalidException(problems);
        }
        CapabilityManifest manifest = json.treeToValue(document, CapabilityManifest.class);
        SemverRange range = SemverRange.parse(manifest.engines().armature()).orElseThrow();
        if (!range.includes(engine)) {
            throw new CapabilityIncompatibleException(manifest.id(), range.toString(), engine);
        }
        return manifest;
    }

    private void requireManage(Actor actor, String id) {
        if (!mayManage(actor)) {
            throw new NotPermittedException("This needs the 'capability:manage' permission, which you do not have. "
                    + "Ask a Capability Admin to register or change capability '" + id + "'.");
        }
    }
}
