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

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code { "@type": "RestSource", "endpoint": { "id": "..." }, "path": "/service?x=1" }}: reads JSON
 * with {@code GET} from a REST endpoint defined under {@code /api/endpoints} (SPEC-73).
 *
 * <h2>Pattern</h2>
 * Strategy with registry: a concrete Strategy for {@code @type} {@code RestSource}.
 *
 * <h2>Principle</h2>
 * Open/Closed: added after {@link StaticJsonSource} without changing it, the registry, or any host
 * ({@code DataSourceOpenClosedTest}), which is the measure the plan set for INC-04.
 *
 * <h2>Why here</h2>
 * The server fetches, so an endpoint's credential is applied here and never reaches a browser.
 * Addresses are limited (SPEC-INC-04, decision 3): one starting with {@code /} is this backend's own
 * (the demo services); any other needs its host in {@code armature.datasource.allowed-hosts}.
 * Redirects are not followed, so an allowed host cannot send the request somewhere else.
 *
 * <h2>How to extend</h2>
 * Leave it alone for a new protocol; write a new strategy. Change it only for REST itself (for
 * example another authentication type).
 *
 * <h2>See also</h2>
 * {@link DataSourceStrategy}, {@link EndpointStore}, {@code docs/help/problems/data-source-invalid.md}.
 */
@Component
@DesignPattern(pattern = Pattern.STRATEGY_REGISTRY, role = "ConcreteStrategy", doc = "docs/patterns/strategy-registry.md")
public class RestSource implements DataSourceStrategy {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    private final EndpointStore endpoints;
    private final JsonMapper json;
    private final Environment environment;
    private final List<String> allowedHosts;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER).build();

    public RestSource(EndpointStore endpoints, JsonMapper json, Environment environment,
            @Value("${armature.datasource.allowed-hosts:}") List<String> allowedHosts) {
        this.endpoints = endpoints;
        this.json = json;
        this.environment = environment;
        this.allowedHosts = allowedHosts.stream().map(host -> host.trim().toLowerCase(Locale.ROOT))
                .filter(host -> !host.isEmpty()).toList();
    }

    @Override
    public String type() {
        return "RestSource";
    }

    @Override
    public JsonNode fetch(DataSourceSpec spec) {
        URI address = address(spec);
        HttpRequest.Builder request = HttpRequest.newBuilder(address).timeout(READ_TIMEOUT)
                .header("Accept", "application/json").GET();
        EndpointStore.Connection connection = connection(spec);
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
        if (response.statusCode() < 200 || response.statusCode() > 299) {
            throw new DataSourceUnavailableException("The endpoint '" + connection.name() + "' answered "
                    + response.statusCode() + ".");
        }
        try {
            return json.readTree(response.body());
        } catch (JacksonException e) {
            throw new DataSourceUnavailableException("The endpoint '" + connection.name() + "' did not answer with JSON.");
        }
    }

    /** A change under an address covers this source when the address it reads starts with it. */
    @Override
    public boolean covers(DataSourceSpec spec, String address) {
        String read;
        try {
            read = connection(spec).address() + spec.text("path").orElse("");
        } catch (DataSourceInvalidException e) {
            return false;
        }
        return read.equals(address) || read.startsWith(address) && "/?#".indexOf(read.charAt(address.length())) >= 0;
    }

    /** The address to read: the endpoint's address plus the source's {@code path}, checked against the allow list. */
    URI address(DataSourceSpec spec) {
        EndpointStore.Connection connection = connection(spec);
        String text = connection.address() + spec.text("path").orElse("");
        if (text.startsWith("/") && !text.startsWith("//")) {
            return URI.create(localBase() + text);
        }
        URI uri;
        try {
            uri = URI.create(text);
        } catch (IllegalArgumentException e) {
            throw new DataSourceInvalidException("'" + text + "' is not an address.", "/path");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        if (!List.of("http", "https").contains(scheme) || !allowedHosts.contains(host)) {
            throw new DataSourceInvalidException("the address's host '" + host + "' is not one Armature may read "
                    + "(armature.datasource.allowed-hosts).", "/endpoint/id");
        }
        return uri;
    }

    private EndpointStore.Connection connection(DataSourceSpec spec) {
        String id = spec.object("endpoint").flatMap(endpoint -> endpoint.get("id") != null && endpoint.get("id").isString()
                ? Optional.of(endpoint.get("id").asString()) : Optional.empty())
                .orElseThrow(() -> new DataSourceInvalidException("a RestSource names its endpoint.", "/endpoint/id"));
        return endpoints.connection(id).orElseThrow(() -> new DataSourceInvalidException("there is no endpoint '" + id + "'.",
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

    /** This backend, as it can reach itself: the port it actually listens on (random in tests). */
    private String localBase() {
        String port = environment.getProperty("local.server.port", environment.getProperty("server.port", "8080"));
        return "http://localhost:" + port;
    }
}
