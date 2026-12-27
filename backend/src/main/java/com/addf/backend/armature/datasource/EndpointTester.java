package com.addf.backend.armature.datasource;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Reads an endpoint as someone describes it, before it is saved (SPEC-INC-14, 14a), through the same
 * {@link EndpointClient} gadgets use, so a test passes exactly when a gadget could read it.
 */
@Component
class EndpointTester {

    static final int MAX_ENTRIES = 5;
    static final int MAX_TEXT = 200;

    private final EndpointClient client;
    private final EndpointStore store;
    private final JsonMapper json;

    EndpointTester(EndpointClient client, EndpointStore store, JsonMapper json) {
        this.client = client;
        this.store = store;
        this.json = json;
    }

    /**
     * @param id the saved endpoint being edited, whose credential is used when the request has none; or {@code null}
     * @throws DataSourceInvalidException when the address may not be read
     * @throws DataSourceUnavailableException when it does not answer with JSON
     */
    EndpointTest test(String id, EndpointWriteRequest request) {
        String credential = request.credentialValue();
        if ((credential == null || credential.isBlank()) && id != null) {
            credential = store.connection(id).map(EndpointStore.Connection::credentialValue).orElse(null);
        }
        EndpointStore.Connection connection = new EndpointStore.Connection(name(request), address(request),
                request.authType(), request.authHeaderName(), request.credentialUser(), credential);
        long started = System.nanoTime();
        EndpointClient.Answer answer = client.send(connection, "GET", "", null);
        long milliseconds = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
        JsonNode value = answer.json(connection.name());
        AtomicBoolean shortened = new AtomicBoolean();
        return new EndpointTest("EndpointTest", milliseconds, shorten(value, shortened), shortened.get());
    }

    private static String name(EndpointWriteRequest request) {
        return request.name() == null || request.name().isBlank() ? address(request) : request.name();
    }

    private static String address(EndpointWriteRequest request) {
        return request.address() == null ? "" : request.address().trim();
    }

    /** The value with at most {@link #MAX_ENTRIES} entries in each list and {@link #MAX_TEXT} characters in each text. */
    private JsonNode shorten(JsonNode value, AtomicBoolean shortened) {
        if (value.isArray()) {
            ArrayNode few = json.createArrayNode();
            value.valueStream().limit(MAX_ENTRIES).forEach(entry -> few.add(shorten(entry, shortened)));
            shortened.compareAndSet(false, value.size() > MAX_ENTRIES);
            return few;
        }
        if (value.isObject()) {
            ObjectNode copy = json.createObjectNode();
            value.properties().forEach(member -> copy.set(member.getKey(), shorten(member.getValue(), shortened)));
            return copy;
        }
        if (value.isString() && value.asString().length() > MAX_TEXT) {
            shortened.set(true);
            return json.getNodeFactory().stringNode(value.asString().substring(0, MAX_TEXT) + "…");
        }
        return value;
    }
}
