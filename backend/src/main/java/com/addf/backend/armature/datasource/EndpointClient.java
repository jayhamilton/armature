package com.addf.backend.armature.datasource;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Talks HTTP to a REST endpoint defined under {@code /api/endpoints} (SPEC-73), the one place that turns an
 * endpoint and a path into an address and applies its credential. Addresses are limited (SPEC-INC-04, decision
 * 3): one starting with {@code /} is this backend's own (the demo services); any other needs its host to be one of
 * the {@link ReachableHosts}. Redirects are not followed, so an allowed host cannot send the
 * request somewhere else.
 *
 * <p>{@code RestSource} reads through it, and since SPEC-INC-06, 06c, a capability's commands write through it,
 * so a write gets exactly the allow list and credentials a read gets. It is not a data source strategy, so
 * nothing that uses it names one.
 */
@Component
public class EndpointClient {

    static final String PATH_RULE = "a path starts with / or ? and does not go up with '..'.";

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    private final EndpointStore endpoints;
    private final JsonMapper json;
    private final Environment environment;
    private final ReachableHosts hosts;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER).build();

    public EndpointClient(EndpointStore endpoints, JsonMapper json, Environment environment, ReachableHosts hosts) {
        this.endpoints = endpoints;
        this.json = json;
        this.environment = environment;
        this.hosts = hosts;
    }

    /** What an endpoint answered: its status and its body, when it sent JSON. */
    public record Answer(int status, JsonNode body) {
        public boolean ok() {
            return status >= 200 && status <= 299;
        }

        /**
         * The JSON it answered.
         *
         * @param endpoint the endpoint's name, for the message
         * @throws DataSourceUnavailableException when it answered an error, or something that is not JSON
         */
        JsonNode json(String endpoint) {
            if (!ok()) {
                throw new DataSourceUnavailableException("The endpoint '" + endpoint + "' answered " + status + ".");
            }
            if (body == null) {
                throw new DataSourceUnavailableException("The endpoint '" + endpoint + "' did not answer with JSON.");
            }
            return body;
        }
    }

    /**
     * Sends a request and answers whatever the endpoint answered.
     *
     * @param body the JSON body, or {@code null} to send none
     * @throws DataSourceInvalidException when there is no such endpoint or its address may not be reached
     * @throws DataSourceUnavailableException when the endpoint cannot be reached
     */
    public Answer send(String endpointId, String method, String path, JsonNode body) {
        return send(connection(endpointId), method, path, body);
    }

    /** The same for an endpoint that need not be saved, so it can be tested first (SPEC-INC-14, 14a). */
    Answer send(EndpointStore.Connection connection, String method, String path, JsonNode body) {
        HttpRequest.Builder request = HttpRequest.newBuilder(allowed(connection.organizationId(),
                joined(connection.address(), path))).timeout(READ_TIMEOUT)
                .header("Accept", "application/json");
        if (body == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
        }
        authenticate(request, connection);
        HttpResponse<byte[]> response;
        try {
            response = http.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException e) {
            throw new DataSourceUnavailableException("The endpoint '" + connection.name() + "' did not answer ("
                    + e.getClass().getSimpleName() + ").");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DataSourceUnavailableException("Reading the endpoint '" + connection.name() + "' was interrupted.");
        }
        JsonNode answer;
        try {
            answer = response.body().length == 0 ? null : json.readTree(response.body());
        } catch (JacksonException notJson) {
            answer = null;
        }
        return new Answer(response.statusCode(), answer);
    }

    /** The endpoint's name, for messages. */
    public String name(String endpointId) {
        return found(endpoints.find(endpointId), endpointId).name();
    }

    /** The address as written, before it is resolved: the endpoint's address plus the path. */
    public String written(String endpointId, String path) {
        return joined(found(endpoints.find(endpointId), endpointId).address(), path);
    }

    private static String joined(String address, String path) {
        String added = path == null ? "" : path;
        if (!staysUnder(added)) {
            throw new DataSourceInvalidException(PATH_RULE, "/path");
        }
        return address + added;
    }

    /**
     * Whether a path only adds to the address an administrator gave, whose credential goes with the request
     * (SPEC-INC-14, decision 7): {@code @other.example/} would make the address a user name, and {@code ..} would climb
     * out of it.
     */
    static boolean staysUnder(String path) {
        if (path.isEmpty()) {
            return true;
        }
        String plain = path.split("[?#]", 2)[0].toLowerCase(Locale.ROOT).replace("%2e", ".").replace("%2f", "/")
                .replace("%5c", "/").replace('\\', '/');
        return (path.startsWith("/") || path.startsWith("?")) && !List.of(plain.split("/")).contains("..");
    }

    /**
     * An address of the platform's own as written, such as an MCP server's (SPEC-INC-07, 07a): one starting with
     * {@code /} is this backend's own, any other needs {@code http} or {@code https} and its host in
     * {@code armature.datasource.allowed-hosts}. What one organization approved does not count here.
     *
     * @throws DataSourceInvalidException when the address may not be reached
     */
    public URI allowed(String text) {
        return allowed(null, text);
    }

    private URI allowed(String organizationId, String text) {
        URI uri;
        try {
            if (text.startsWith("/") && !text.startsWith("//")) {
                return URI.create(localBase() + text);
            }
            uri = URI.create(text);
        } catch (IllegalArgumentException e) {
            throw new DataSourceInvalidException("'" + text + "' is not an address.", "/path");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        if (!List.of("http", "https").contains(scheme) || host.isEmpty()) {
            throw new DataSourceInvalidException("'" + text + "' does not start with http:// or https:// and a host.",
                    "/endpoint/id");
        }
        hosts.check(organizationId, host);
        return uri;
    }

    private EndpointStore.Connection connection(String id) {
        return found(endpoints.connection(id), id);
    }

    private static <T> T found(Optional<T> endpoint, String id) {
        return endpoint.orElseThrow(() -> new DataSourceInvalidException("there is no endpoint '" + id + "'.",
                "/endpoint/id"));
    }

    private static void authenticate(HttpRequest.Builder request, EndpointStore.Connection connection) {
        String secret = connection.credentialValue();
        if (secret == null || secret.isBlank()) {
            return;
        }
        if ("header".equals(connection.authType()) && connection.authHeaderName() != null
                && !connection.authHeaderName().isBlank()) {
            request.header(connection.authHeaderName(), secret);
        } else if ("basic".equals(connection.authType())) {
            String user = connection.credentialUser() == null ? "" : connection.credentialUser();
            request.header("Authorization", "Basic " + Base64.getEncoder()
                    .encodeToString((user + ":" + secret).getBytes(StandardCharsets.UTF_8)));
        }
    }

    private String localBase() {
        String port = environment.getProperty("local.server.port", environment.getProperty("server.port", "8080"));
        return "http://localhost:" + port;
    }
}
