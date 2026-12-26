package com.addf.backend.armature.hub;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.addf.backend.armature.answer.PinnedAnswerFact;
import com.addf.backend.armature.board.BoardLifecycleEvent;
import com.addf.backend.armature.capability.CapabilityEventReceived;
import com.addf.backend.armature.datasource.EndpointClient;
import com.addf.backend.armature.datasource.WebhookSignature;
import com.addf.backend.armature.identity.ActingAs;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.problem.ProblemException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Delivers Armature's events to hub subscribers (SPEC-INC-09, 09b). After the change commits (or at once without a
 * transaction), each event goes to every subscription that asked for its type, on its own virtual thread:
 *
 * <ol>
 * <li>the subscriber is resolved and asked, as themselves, whether they may see the event ({@link HubAudience});
 * one who may not is skipped and nothing is recorded;</li>
 * <li>the event is sent as a CloudEvent 1.0 in structured JSON ({@code application/cloudevents+json}, decision 8),
 * signed the Standard Webhooks way with the subscription's secret, the webhook id being the event's id;</li>
 * <li>a callback that does not answer 2xx is tried again after {@code armature.hub.retry-delays} (one second, then
 * five); the last try is kept on the subscription as {@code lastDelivery}.</li>
 * </ol>
 *
 * <p>The callback is checked against the allow list again for each delivery, redirects are not followed, and the
 * callback's answer body is ignored.
 */
@Component
class HubDeliverer implements DisposableBean {

    static final String CLOUD_EVENTS_JSON = "application/cloudevents+json";
    static final String SCHEMAS = "https://jayhamilton.github.io/armature/contracts/events/";

    private static final Logger log = LoggerFactory.getLogger(HubDeliverer.class);

    private final HubSubscriptionRepository subscriptions;
    private final List<HubAudience<?>> audiences;
    private final ActorResolver actors;
    private final EndpointClient endpoints;
    private final JsonMapper json;
    private final List<Duration> retryDelays;
    private final Clock clock = Clock.systemUTC();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
            .followRedirects(HttpClient.Redirect.NEVER).build();
    private final ExecutorService deliveries = Executors.newVirtualThreadPerTaskExecutor();

    HubDeliverer(HubSubscriptionRepository subscriptions, List<HubAudience<?>> audiences, ActorResolver actors,
            EndpointClient endpoints, JsonMapper json,
            @Value("${armature.hub.retry-delays:PT1S,PT5S}") List<Duration> retryDelays) {
        this.subscriptions = subscriptions;
        this.audiences = List.copyOf(audiences);
        this.actors = actors;
        this.endpoints = endpoints;
        this.json = json;
        this.retryDelays = List.copyOf(retryDelays);
    }

    @TransactionalEventListener(fallbackExecution = true)
    void board(BoardLifecycleEvent event) {
        publish(event);
    }

    @TransactionalEventListener(fallbackExecution = true)
    void answer(PinnedAnswerFact event) {
        publish(event);
    }

    @TransactionalEventListener(fallbackExecution = true)
    void capability(CapabilityEventReceived event) {
        publish(event);
    }

    /** Sends the event to every subscription that asked for its type, each on its own thread. */
    void publish(Object event) {
        audience(event).ifPresent(audience -> {
            String type = audience.type(event);
            for (HubSubscription subscription : subscriptions.findWanting(type)) {
                deliveries.submit(() -> deliver(audience, event, subscription));
            }
        });
    }

    @SuppressWarnings("unchecked")
    private Optional<HubAudience<Object>> audience(Object event) {
        return audiences.stream().filter(audience -> audience.events().isInstance(event))
                .map(audience -> (HubAudience<Object>) audience).findFirst();
    }

    private void deliver(HubAudience<Object> audience, Object event, HubSubscription subscription) {
        try {
            Optional<Actor> subscriber = actors.resolve(subscription.ownerId(), Map.of());
            if (subscriber.isEmpty() || !ActingAs.actor(subscriber.get(), () -> audience.reaches(event, subscriber.get()))) {
                return;
            }
            String body = json.writeValueAsString(cloudEvent(audience, event));
            String id = audience.id(event);
            int status = 0;
            int attempts = 0;
            for (int attempt = 0; attempt <= retryDelays.size(); attempt++) {
                if (attempt > 0) {
                    Thread.sleep(retryDelays.get(attempt - 1));
                }
                attempts++;
                status = send(subscription, id, body);
                if (status >= 200 && status <= 299) {
                    break;
                }
            }
            HubSubscription.Delivery delivery = new HubSubscription.Delivery(id, audience.type(event), clock.instant(),
                    status, attempts);
            subscriptions.findById(subscription.id()).ifPresent(current -> subscriptions.save(current.delivered(delivery)));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException e) {
            log.warn("Delivering an event to hub subscription {} failed", subscription.id(), e);
        }
    }

    /** The CloudEvent, structured mode: the context attributes, then the event itself as {@code data}. */
    private ObjectNode cloudEvent(HubAudience<Object> audience, Object event) {
        ObjectNode cloudEvent = json.createObjectNode();
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put("specversion", "1.0");
        attributes.put("id", audience.id(event));
        attributes.put("source", audience.source());
        attributes.put("type", audience.type(event));
        attributes.put("subject", audience.subject(event));
        attributes.put("time", json.valueToTree(event).path("time").asString(clock.instant().toString()));
        attributes.put("datacontenttype", "application/json");
        attributes.put("dataschema", SCHEMAS + audience.type(event) + ".v1.schema.json");
        attributes.forEach((name, value) -> cloudEvent.put(name, (String) value));
        cloudEvent.set("data", json.valueToTree(event));
        return cloudEvent;
    }

    /** One try: the callback's status, or 0 when it could not be reached or may not be any more. */
    private int send(HubSubscription subscription, String id, String body) {
        URI callback;
        try {
            callback = endpoints.allowed(subscription.callback());
        } catch (ProblemException notAllowed) {
            return 0;
        }
        HttpRequest.Builder request = HttpRequest.newBuilder(callback).timeout(Duration.ofSeconds(10))
                .header("Content-Type", CLOUD_EVENTS_JSON).POST(HttpRequest.BodyPublishers.ofString(body));
        WebhookSignature.headers(subscription.secret(), id, clock.instant(), body).forEach(request::header);
        try {
            return http.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
        } catch (IOException unreachable) {
            return 0;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return 0;
        }
    }

    @Override
    public void destroy() {
        deliveries.shutdownNow();
    }
}
