package com.addf.backend.armature.capability;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import com.addf.backend.armature.datasource.EndpointClient;
import com.addf.backend.armature.datasource.WebhookSignature;
import com.addf.backend.armature.problem.ProblemException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Subscribes Armature to the events each capability's service sends (SPEC-INC-09, 09a, decision 2). For each hub a
 * registered, enabled capability names ({@code contributes.events[].hub}), Armature registers at the service's
 * TMF hub like any TMF client: {@code POST {hub}} with its callback, the event types as the query, and a signing
 * secret (Armature's extension to the TMF hub, decision 3). The hub's subscription id and the secret are kept in
 * memory; after a restart Armature subscribes again with a new secret.
 *
 * <p>When: once the application is ready (the server answers, so a hub on this backend can be reached), when a
 * capability is registered, upgraded, enabled, or disabled, and every {@code armature.capability.webhook-retry} for
 * any hub that did not answer. A disabled or removed capability's subscriptions are deleted ({@code DELETE
 * {hub}/{id}}), so its service stops calling.
 *
 * <p>The callback is {@code <base>/listener/capability/<id>}: for a hub on this backend (an endpoint address starting
 * with {@code /}), this backend's own address as {@link EndpointClient} reaches it; otherwise
 * {@code armature.capability.callback-base}, the issuer unless set, which is where outside services reach Armature.
 */
@Component
public class CapabilityWebhooks implements DisposableBean {

    /** Where a capability's service calls back. */
    public static final String LISTENER = "/listener/capability/";

    private static final Logger log = LoggerFactory.getLogger(CapabilityWebhooks.class);

    /** One subscription at one hub: what Armature asked for, and what it needs to check calls and unsubscribe. */
    record Subscription(String endpoint, String path, Set<String> types, String hubId, String secret) {

        boolean sameAs(Hub hub) {
            return endpoint.equals(hub.endpoint()) && path.equals(hub.path()) && types.equals(hub.types());
        }
    }

    /** A hub a manifest names, with every event type it delivers. */
    record Hub(String endpoint, String path, Set<String> types) {
    }

    private final CapabilityRegistry registry;
    private final EndpointClient endpoints;
    private final JsonMapper json;
    private final String callbackBase;
    private final Map<String, List<Subscription>> subscriptions = new ConcurrentHashMap<>();
    private final AtomicBoolean ready = new AtomicBoolean();
    private final ExecutorService work = Executors.newSingleThreadExecutor(Thread.ofPlatform()
            .name("capability-webhooks").daemon().factory());
    private final ScheduledExecutorService retries = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform()
            .name("capability-webhooks-retry").daemon().factory());

    public CapabilityWebhooks(CapabilityRegistry registry, EndpointClient endpoints, JsonMapper json,
            @Value("${armature.capability.callback-base:${armature.identity.issuer}}") String callbackBase,
            @Value("${armature.capability.webhook-retry:PT5M}") Duration retry) {
        this.registry = registry;
        this.endpoints = endpoints;
        this.json = json;
        this.callbackBase = callbackBase.endsWith("/") ? callbackBase.substring(0, callbackBase.length() - 1)
                : callbackBase;
        retries.scheduleWithFixedDelay(this::everyCapability, retry.toMillis(), retry.toMillis(), TimeUnit.MILLISECONDS);
    }

    /** At start, in this thread, so a hub on this backend has its subscriptions before the first request. */
    @EventListener(ApplicationReadyEvent.class)
    void ready() {
        ready.set(true);
        everyCapability();
    }

    @EventListener
    void changed(CapabilityStateChanged change) {
        if (ready.get()) {
            work.submit(() -> sync(change.capabilityId()));
        }
    }

    /**
     * Whether a call to the capability's listener is signed by one of its hubs. Empty headers, an old timestamp, or
     * a capability with no subscription do not verify.
     */
    public boolean verifies(String capabilityId, String id, String timestamp, String signature, String body) {
        return subscriptions.getOrDefault(capabilityId, List.of()).stream().anyMatch(subscription ->
                WebhookSignature.verifies(subscription.secret(), id, timestamp, signature, body, Instant.now()));
    }

    /** Whether Armature holds a subscription for the capability now (for tests and the listener's messages). */
    public boolean subscribed(String capabilityId) {
        return !subscriptions.getOrDefault(capabilityId, List.of()).isEmpty();
    }

    /** The secret of the capability's first subscription: for tests, which sign calls as its hub would. */
    Optional<String> secret(String capabilityId) {
        return subscriptions.getOrDefault(capabilityId, List.of()).stream().map(Subscription::secret).findFirst();
    }

    /** Brings every capability's subscriptions in line with its manifest and state; for tests, waits for none. */
    public void everyCapability() {
        try {
            Set<String> ids = new TreeSet<>(subscriptions.keySet());
            registry.capabilities().forEach(capability -> ids.add(capability.id()));
            ids.forEach(this::sync);
        } catch (RuntimeException e) {
            log.warn("Subscribing to capability hubs failed", e);
        }
    }

    /** Subscribes where the manifest asks and Armature is not yet subscribed; unsubscribes where it no longer asks. */
    synchronized void sync(String capabilityId) {
        Map<String, Hub> wanted = registry.find(capabilityId)
                .filter(capability -> !(capability.state() instanceof CapabilityState.Disabled))
                .map(CapabilityWebhooks::hubs).orElse(Map.of());
        List<Subscription> kept = new ArrayList<>();
        for (Subscription held : subscriptions.getOrDefault(capabilityId, List.of())) {
            Hub hub = wanted.get(held.endpoint() + held.path());
            if (hub != null && held.sameAs(hub)) {
                kept.add(held);
            } else {
                unsubscribe(capabilityId, held);
            }
        }
        for (Hub hub : wanted.values()) {
            if (kept.stream().noneMatch(held -> held.sameAs(hub))) {
                subscribe(capabilityId, hub).ifPresent(kept::add);
            }
        }
        if (kept.isEmpty()) {
            subscriptions.remove(capabilityId);
        } else {
            subscriptions.put(capabilityId, List.copyOf(kept));
        }
    }

    private static Map<String, Hub> hubs(Capability capability) {
        Map<String, Hub> hubs = new LinkedHashMap<>();
        for (CapabilityManifest.Event event : capability.manifest().contributes().events()) {
            if (event.hub() == null) {
                continue;
            }
            String path = event.hub().effectivePath();
            Hub before = hubs.get(event.hub().endpoint() + path);
            Set<String> types = new TreeSet<>(before == null ? Set.of() : before.types());
            types.add(event.type());
            hubs.put(event.hub().endpoint() + path, new Hub(event.hub().endpoint(), path, Set.copyOf(types)));
        }
        return hubs;
    }

    private Optional<Subscription> subscribe(String capabilityId, Hub hub) {
        String secret = WebhookSignature.newSecret();
        ObjectNode request = json.createObjectNode();
        request.put("callback", callback(capabilityId, hub));
        request.put("query", "eventType=" + String.join(",", new TreeSet<>(hub.types())));
        request.put("secret", secret);
        try {
            EndpointClient.Answer answer = endpoints.send(hub.endpoint(), "POST", hub.path(), request);
            JsonNode id = answer.body() == null ? null : answer.body().get("id");
            if (!answer.ok() || id == null || !id.isValueNode()) {
                log.warn("The hub of capability {} at {} refused the subscription ({})", capabilityId,
                        endpoints.written(hub.endpoint(), hub.path()), answer.status());
                return Optional.empty();
            }
            log.info("Subscribed to {} at {} for capability {}", hub.types(), endpoints.written(hub.endpoint(),
                    hub.path()), capabilityId);
            return Optional.of(new Subscription(hub.endpoint(), hub.path(), hub.types(), id.asString(), secret));
        } catch (ProblemException unreachable) {
            log.warn("The hub of capability {} did not answer: {}", capabilityId, unreachable.detail());
            return Optional.empty();
        }
    }

    private void unsubscribe(String capabilityId, Subscription held) {
        try {
            endpoints.send(held.endpoint(), "DELETE", held.path() + "/" + held.hubId(), null);
        } catch (ProblemException unreachable) {
            // The secret is forgotten either way, so the hub's calls are refused from now on.
            log.warn("Unsubscribing capability {} from its hub failed: {}", capabilityId, unreachable.detail());
        }
    }

    private String callback(String capabilityId, Hub hub) {
        String address = endpoints.written(hub.endpoint(), "");
        if (address.startsWith("/") && !address.startsWith("//")) {
            return endpoints.allowed(LISTENER + capabilityId).toString();
        }
        return callbackBase + LISTENER + capabilityId;
    }

    @Override
    public void destroy() {
        work.shutdownNow();
        retries.shutdownNow();
    }
}
