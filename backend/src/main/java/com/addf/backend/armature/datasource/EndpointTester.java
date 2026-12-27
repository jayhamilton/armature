package com.addf.backend.armature.datasource;

import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Reads an endpoint as someone describes it, before it is saved (SPEC-INC-14, 14a), through the same
 * {@link EndpointClient} gadgets use, so a test passes exactly when a gadget could read it.
 */
@Component
class EndpointTester {

    private final EndpointClient client;
    private final EndpointStore store;
    private final Shortener shortener;

    EndpointTester(EndpointClient client, EndpointStore store, Shortener shortener) {
        this.client = client;
        this.store = store;
        this.shortener = shortener;
    }

    /**
     * @param organizationId whose endpoint it is or would be
     * @param id the saved endpoint being edited, whose credential is used when the request has none; or {@code null}
     * @throws DataSourceInvalidException when the address may not be read
     * @throws DataSourceUnavailableException when it does not answer with JSON
     */
    EndpointTest test(String organizationId, String id, EndpointWriteRequest request) {
        EndpointStore.Connection connection = store.described(organizationId, id, request);
        long started = System.nanoTime();
        EndpointClient.Answer answer = client.send(connection, "GET", "", null);
        long milliseconds = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
        JsonNode value = answer.json(connection.name());
        Shortener.Short few = shortener.shorten(value, Shortener.MAX_ENTRIES);
        return new EndpointTest("EndpointTest", milliseconds, few.value(), few.shortened());
    }
}
