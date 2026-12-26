package com.addf.backend.armature.hub;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import com.addf.backend.armature.datasource.EndpointClient;
import com.addf.backend.armature.datasource.WebhookSignature;
import com.addf.backend.armature.identity.AccessPolicy;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Permission;
import com.addf.backend.armature.identity.ProtectedResource;
import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import com.addf.backend.armature.problem.NotPermittedException;
import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ResourceNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Makes, reads, and removes subscriptions at {@code /hub} (SPEC-INC-09, 09b). Anyone signed in may subscribe; a
 * subscription is its maker's, and anyone else's is not found. A callback must be an address Armature may reach
 * ({@link EndpointClient#allowed}: a host on {@code armature.datasource.allowed-hosts}, or a path on Armature
 * itself), so a subscription cannot make Armature call an internal address. Event types must be ones some
 * {@link HubAudience} delivers.
 */
@Service
public class HubService {

    private final HubSubscriptionRepository subscriptions;
    private final EndpointClient endpoints;
    private final List<HubAudience<?>> audiences;
    private final AccessPolicy access;
    private final Clock clock = Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));

    public HubService(HubSubscriptionRepository subscriptions, EndpointClient endpoints, List<HubAudience<?>> audiences,
            AccessPolicy access) {
        this.access = access;
        this.subscriptions = subscriptions;
        this.endpoints = endpoints;
        this.audiences = List.copyOf(audiences);
    }

    /** Every event type the hub delivers, sorted. */
    public Set<String> types() {
        Set<String> types = new TreeSet<>();
        audiences.forEach(audience -> types.addAll(audience.types()));
        return types;
    }

    /**
     * Subscribes the actor.
     *
     * @param query TMF 630's {@code eventType=a,b}; empty or {@code null} for every type
     * @throws InvalidRequestException naming {@code /callback} or {@code /query}
     */
    public HubSubscription subscribe(Actor actor, String callback, String query) {
        ProtectedResource organization = new ProtectedResource("Hub", actor.organizationId(), actor.organizationId(),
                null, null);
        if (!access.permits(actor, Permission.HUB_SUBSCRIBE, organization)) {
            throw new NotPermittedException("Subscribing at /hub sends your organization's events to another system, "
                    + "so it needs the 'hub:subscribe' permission, which you do not have. Ask an admin of your "
                    + "organization for it.");
        }
        List<FieldProblem> problems = new ArrayList<>();
        if (callback == null || callback.isBlank()) {
            problems.add(new FieldProblem("/callback", "is required: the address Armature delivers events to."));
        } else {
            try {
                endpoints.allowed(callback);
            } catch (ProblemException refused) {
                problems.add(new FieldProblem("/callback", refused.detail()));
            }
        }
        Set<String> types = types(query, problems);
        if (!problems.isEmpty()) {
            throw new InvalidRequestException(problems);
        }
        return subscriptions.save(new HubSubscription(UUID.randomUUID().toString(), actor.organizationId(),
                actor.userId(), callback, types, WebhookSignature.newSecret(), clock.instant(), null));
    }

    /** The actor's own subscriptions, oldest first. */
    public List<HubSubscription> subscriptions(Actor actor) {
        return subscriptions.findByOwner(actor.organizationId(), actor.userId());
    }

    /** One of the actor's subscriptions; anyone else's is not found. */
    public HubSubscription subscription(Actor actor, String id) {
        return subscriptions.findById(id)
                .filter(found -> found.ownerId().equals(actor.userId())
                        && found.organizationId().equals(actor.organizationId()))
                .orElseThrow(() -> new ResourceNotFoundException("hub subscription", id));
    }

    /** Removes one of the actor's subscriptions; deliveries stop at once. */
    public void unsubscribe(Actor actor, String id) {
        subscriptions.delete(subscription(actor, id).id());
    }

    private Set<String> types(String query, List<FieldProblem> problems) {
        if (query == null || query.isBlank()) {
            return Set.of();
        }
        Set<String> known = types();
        Set<String> asked = new LinkedHashSet<>();
        for (String part : query.split("&")) {
            if (!part.startsWith("eventType=")) {
                problems.add(new FieldProblem("/query", "only eventType=<type>,<type> is supported, not '" + part + "'."));
                continue;
            }
            Arrays.stream(part.substring("eventType=".length()).split(",")).map(String::trim)
                    .filter(type -> !type.isEmpty()).forEach(asked::add);
        }
        for (String type : asked) {
            if (!known.contains(type)) {
                problems.add(new FieldProblem("/query", "'" + type + "' is not an event type the hub delivers; use "
                        + "one of " + known + "."));
            }
        }
        return asked;
    }
}
