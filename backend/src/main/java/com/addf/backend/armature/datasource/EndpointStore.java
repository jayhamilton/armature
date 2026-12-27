package com.addf.backend.armature.datasource;

import java.net.URI;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import org.springframework.stereotype.Component;

/**
 * The endpoints there are, of two kinds (SPEC-INC-14, 14c). Those an administrator defined belong to their organization
 * and are kept in the {@link EndpointRepository}. Those a capability brings belong to the platform, so every
 * organization's gadgets can read them; the capability's manifest is what keeps them, so they are only remembered here.
 */
@Component
public class EndpointStore {

    static final int MAX_NAME = 100;
    static final int MAX_TEXT = 2_000;
    private static final Set<String> AUTH_TYPES = Set.of("none", "header", "basic");

    /** The capabilities' endpoints, by id. They have no credentials. */
    private final Map<String, SavedEndpoint> contributed = new ConcurrentHashMap<>();
    private final EndpointRepository saved;
    private final Clock clock = Clock.systemUTC();

    EndpointStore(EndpointRepository saved) {
        this.saved = saved;
    }

    /** What an organization's gadgets and datasets can read, by name. */
    List<SavedEndpoint> findFor(String organizationId) {
        return Stream.concat(contributed.values().stream(), saved.findByOrganization(organizationId).stream())
                .sorted(Comparator.comparing(SavedEndpoint::name, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(SavedEndpoint::id))
                .toList();
    }

    SavedEndpoint create(String organizationId, EndpointWriteRequest request) {
        return saved.save(endpoint(UUID.randomUUID().toString(), organizationId, request),
                usesCredential(request) ? given(request) : null);
    }

    /** The endpoint changed, or empty when the organization has none with this id. */
    Optional<SavedEndpoint> update(String organizationId, String id, EndpointWriteRequest request) {
        return own(organizationId, id).map(existing -> {
            SavedEndpoint changed = endpoint(id, organizationId, request);
            return saved.save(changed, credentialFor(existing, request));
        });
    }

    boolean delete(String organizationId, String id) {
        Optional<SavedEndpoint> existing = own(organizationId, id);
        existing.ifPresent(endpoint -> saved.deleteById(endpoint.id()));
        return existing.isPresent();
    }

    /** Creates or replaces a capability's endpoint, under the id its manifest gives it (INC-06b). */
    public void contribute(String id, String name, String address, String description, List<EndpointTag> tags) {
        contributed.put(id, new SavedEndpoint(id, null, name, address, description, List.copyOf(tags), "none", null, null,
                clock.instant()));
    }

    /** Removes a capability's endpoint. */
    public void withdraw(String id) {
        contributed.remove(id);
    }

    /** Whether this organization's gadgets and datasets may read through the endpoint. */
    boolean isFor(String organizationId, String id) {
        return contributed.containsKey(id) || own(organizationId, id).isPresent();
    }

    boolean isContributed(String id) {
        return contributed.containsKey(id);
    }

    /**
     * What {@link EndpointClient} needs to call the endpoint, its credential included. Package private: the
     * credential never leaves this module, and never goes back to a browser. Whose endpoint it is was settled when the
     * source was resolved ({@link RestSource#resolve}).
     */
    Optional<Connection> connection(String id) {
        return find(id).map(endpoint -> new Connection(endpoint.organizationId(), endpoint.name(), endpoint.address(),
                endpoint.authType(), endpoint.authHeaderName(), endpoint.credentialUser(),
                "none".equals(endpoint.authType()) ? null : saved.credential(id).orElse(null)));
    }

    /** An endpoint's name and address, without its credential. */
    Optional<SavedEndpoint> find(String id) {
        return Optional.ofNullable(contributed.get(id)).or(() -> saved.findById(id));
    }

    /**
     * An endpoint as {@link EndpointClient} calls it.
     *
     * @param organizationId whose approved hosts it may use; {@code null} for a capability's
     */
    record Connection(String organizationId, String name, String address, String authType, String authHeaderName,
            String credentialUser, String credentialValue) {

        @Override
        public String toString() {
            return "Connection[" + name + ", " + address + "]";
        }
    }

    /** The connection a form describes, which need not be saved; with an id, a blank credential means the saved one. */
    Connection described(String organizationId, String id, EndpointWriteRequest request) {
        String address = request.address() == null ? "" : request.address().strip();
        String credential = id == null ? given(request)
                : own(organizationId, id).map(existing -> credentialFor(existing, request)).orElseGet(() -> given(request));
        return new Connection(organizationId, request.name() == null || request.name().isBlank() ? address : request.name(),
                address, request.authType(), request.authHeaderName(), request.credentialUser(), credential);
    }

    private Optional<SavedEndpoint> own(String organizationId, String id) {
        return saved.findById(id).filter(endpoint -> endpoint.organizationId().equals(organizationId));
    }

    /**
     * The credential a changed endpoint has: the one given, or the saved one when none is. A saved one stays with the
     * service it was given for: otherwise whoever may change an endpoint could have it sent to a host of their own.
     */
    private String credentialFor(SavedEndpoint existing, EndpointWriteRequest request) {
        if (!usesCredential(request)) {
            return null;
        }
        String given = given(request);
        if (given != null) {
            return given;
        }
        String kept = "none".equals(existing.authType()) ? null : saved.credential(existing.id()).orElse(null);
        if (kept != null && !service(existing.address()).equals(service(request.address()))) {
            throw new InvalidRequestException(List.of(new FieldProblem("/credentialValue", "enter the key or password "
                    + "again: the saved one was given for another service.")));
        }
        return kept;
    }

    private static boolean usesCredential(EndpointWriteRequest request) {
        return request.authType() != null && !"none".equals(request.authType());
    }

    private static String given(EndpointWriteRequest request) {
        return request.credentialValue() == null || request.credentialValue().isBlank() ? null : request.credentialValue();
    }

    /** The scheme, host, and port of an address; one of this backend's own has none of them. */
    private static String service(String address) {
        try {
            URI uri = URI.create(address == null ? "" : address.strip());
            return (uri.getScheme() + "://" + uri.getHost() + ":" + uri.getPort()).toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException e) {
            return "not an address: " + address;
        }
    }

    private SavedEndpoint endpoint(String id, String organizationId, EndpointWriteRequest request) {
        List<FieldProblem> problems = new ArrayList<>();
        check(problems, request.name() != null && !request.name().isBlank() && request.name().length() <= MAX_NAME,
                "/name", "an endpoint needs a name of at most " + MAX_NAME + " characters.");
        check(problems, request.address() != null && !request.address().isBlank()
                && request.address().length() <= MAX_TEXT, "/address", "an endpoint needs an address.");
        check(problems, request.description() == null || request.description().length() <= MAX_TEXT, "/description",
                "a description has at most " + MAX_TEXT + " characters.");
        check(problems, request.authType() == null || AUTH_TYPES.contains(request.authType()), "/authType",
                "one of none, header, and basic.");
        if (!problems.isEmpty()) {
            throw new InvalidRequestException(problems);
        }
        return new SavedEndpoint(id, organizationId, request.name().strip(), request.address().strip(),
                request.description() == null ? "" : request.description(),
                request.tags() == null ? List.of() : List.copyOf(request.tags()),
                request.authType() == null ? "none" : request.authType(), request.authHeaderName(),
                request.credentialUser(), clock.instant());
    }

    private static void check(List<FieldProblem> problems, boolean kept, String pointer, String rule) {
        if (!kept) {
            problems.add(new FieldProblem(pointer, rule));
        }
    }
}
