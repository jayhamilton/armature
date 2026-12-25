package com.addf.backend.armature.datasource;

import java.util.Optional;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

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
 * The server fetches, so an endpoint's credential is applied on the server and never reaches a browser.
 * The address allow list and the credential are {@link EndpointClient}'s (since SPEC-INC-06, 06c, which
 * moved them there so a capability's commands use the same ones); this class reads JSON with {@code GET}.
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

    private final EndpointClient client;

    public RestSource(EndpointClient client) {
        this.client = client;
    }

    @Override
    public String type() {
        return "RestSource";
    }

    @Override
    public JsonNode fetch(DataSourceSpec spec) {
        String endpoint = endpoint(spec);
        EndpointClient.Answer answer = client.send(endpoint, "GET", spec.text("path").orElse(""), null);
        if (!answer.ok()) {
            throw new DataSourceUnavailableException("The endpoint '" + client.name(endpoint) + "' answered "
                    + answer.status() + ".");
        }
        if (answer.body() == null) {
            throw new DataSourceUnavailableException("The endpoint '" + client.name(endpoint) + "' did not answer with JSON.");
        }
        return answer.body();
    }

    /** A change under an address covers this source when the address it reads starts with it. */
    @Override
    public boolean covers(DataSourceSpec spec, String address) {
        String read;
        try {
            read = client.written(endpoint(spec), spec.text("path").orElse(""));
        } catch (DataSourceInvalidException e) {
            return false;
        }
        return read.equals(address) || read.startsWith(address) && "/?#".indexOf(read.charAt(address.length())) >= 0;
    }

    private static String endpoint(DataSourceSpec spec) {
        return spec.object("endpoint").flatMap(endpoint -> endpoint.get("id") != null && endpoint.get("id").isString()
                ? Optional.of(endpoint.get("id").asString()) : Optional.empty())
                .orElseThrow(() -> new DataSourceInvalidException("a RestSource names its endpoint.", "/endpoint/id"));
    }
}
