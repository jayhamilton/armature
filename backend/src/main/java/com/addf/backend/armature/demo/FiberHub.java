package com.addf.backend.armature.demo;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

import com.addf.backend.armature.datasource.WebhookSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * The Fiber demo service's TMF hub (SPEC-INC-09, 09a): subscribers register a callback, the event types they want,
 * and a secret; when the fiber's data changes, each matching subscriber gets a TMF event, signed the Standard
 * Webhooks way, as a real service would send it. This is how Armature learns of Fiber's changes since INC-09: the
 * scenario no longer tells it in process.
 *
 * <p>Being an open demo service, it calls back only this backend's own listener ({@code localhost}, this port,
 * {@code /listener/}), so nobody can use it to make Armature's process call somewhere else.
 */
@Component
public class FiberHub implements DisposableBean {

    /** The event types the Fiber service sends, as its manifest declares them. */
    public static final String DEGRADED = "connection.degraded";
    public static final String RESTORED = "connection.restored";
    public static final String CHANGED = "connection.changed";

    private static final Logger log = LoggerFactory.getLogger(FiberHub.class);
    private static final Set<String> TYPES = Set.of(DEGRADED, RESTORED, CHANGED);

    /** A subscription as the hub keeps it. */
    record Subscriber(String id, String callback, Set<String> types, String secret) {

        Map<String, Object> representation() {
            Map<String, Object> shown = new LinkedHashMap<>();
            shown.put("id", id);
            shown.put("href", DemoData.FIBER + "/hub/" + id);
            shown.put("callback", callback);
            shown.put("query", "eventType=" + String.join(",", types.stream().sorted().toList()));
            return shown;
        }
    }

    private final Map<String, Subscriber> subscribers = new ConcurrentHashMap<>();
    private final Environment environment;
    private final JsonMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
            .followRedirects(HttpClient.Redirect.NEVER).build();
    private final ExecutorService deliveries = Executors.newVirtualThreadPerTaskExecutor();

    public FiberHub(Environment environment, JsonMapper json) {
        this.environment = environment;
        this.json = json;
    }

    /** Registers a subscriber, or says why not. */
    Subscriber subscribe(String callback, String query, String secret) {
        if (!callsThisBackend(callback)) {
            throw new IllegalArgumentException("the demo hub calls back only this Armature's /listener/ paths.");
        }
        Set<String> types = types(query);
        Subscriber made = new Subscriber(UUID.randomUUID().toString(), callback, types, secret);
        subscribers.put(made.id(), made);
        return made;
    }

    Optional<Subscriber> subscriber(String id) {
        return Optional.ofNullable(subscribers.get(id));
    }

    List<Subscriber> subscribers() {
        return List.copyOf(subscribers.values());
    }

    boolean unsubscribe(String id) {
        return subscribers.remove(id) != null;
    }

    /** Sends the event to each subscriber that asked for its type, in the background. */
    public void publish(String type, Map<String, Object> event) {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("eventId", UUID.randomUUID().toString());
        message.put("eventTime", Instant.now().toString());
        message.put("eventType", type);
        message.put("event", event);
        String body = json.writeValueAsString(message);
        for (Subscriber subscriber : subscribers.values()) {
            if (subscriber.types().isEmpty() || subscriber.types().contains(type)) {
                deliveries.submit(() -> deliver(subscriber, (String) message.get("eventId"), body));
            }
        }
    }

    private void deliver(Subscriber subscriber, String eventId, String body) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(subscriber.callback()))
                .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (subscriber.secret() != null && !subscriber.secret().isBlank()) {
            WebhookSignature.headers(subscriber.secret(), eventId, Instant.now(), body).forEach(request::header);
        }
        try {
            HttpResponse<Void> answer = http.send(request.build(), HttpResponse.BodyHandlers.discarding());
            if (answer.statusCode() >= 300) {
                log.warn("The subscriber {} refused event {} ({})", subscriber.callback(), eventId, answer.statusCode());
            }
        } catch (IOException e) {
            log.warn("The subscriber {} did not answer ({})", subscriber.callback(), e.getClass().getSimpleName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** {@code eventType=a,b} as TMF 630 writes a hub query; none means every type. */
    private static Set<String> types(String query) {
        if (query == null || query.isBlank()) {
            return Set.of();
        }
        Set<String> types = Arrays.stream(query.split("&")).filter(part -> part.startsWith("eventType="))
                .flatMap(part -> Arrays.stream(part.substring("eventType=".length()).split(",")))
                .map(String::trim).filter(type -> !type.isEmpty()).collect(Collectors.toSet());
        if (!TYPES.containsAll(types)) {
            throw new IllegalArgumentException("the Fiber service sends only " + TYPES.stream().sorted().toList() + ".");
        }
        return Set.copyOf(types);
    }

    private boolean callsThisBackend(String callback) {
        try {
            URI uri = URI.create(callback);
            String port = environment.getProperty("local.server.port", environment.getProperty("server.port", "8080"));
            return "http".equals(uri.getScheme()) && List.of("localhost", "127.0.0.1").contains(uri.getHost())
                    && Integer.toString(uri.getPort()).equals(port) && uri.getPath() != null
                    && uri.getPath().startsWith("/listener/") && uri.getQuery() == null;
        } catch (IllegalArgumentException | NullPointerException notAnAddress) {
            return false;
        }
    }

    @Override
    public void destroy() {
        deliveries.shutdownNow();
    }
}
