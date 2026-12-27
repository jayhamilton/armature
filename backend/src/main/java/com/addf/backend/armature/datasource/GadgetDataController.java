package com.addf.backend.armature.datasource;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

import com.addf.backend.armature.identity.Actor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code /gadgetInstance/{id}/data}: a gadget's data, fetched and shaped on the server. A gadget
 * instance offers the {@code arm:data} link to it exactly when it has a data source.
 */
@PrimaryAdapter
@RestController
@Tag(name = "Gadget data", description = "A gadget's data, read from its data source")
public class GadgetDataController {

    private final GadgetDataService data;
    private final JsonMapper json;

    public GadgetDataController(GadgetDataService data, JsonMapper json) {
        this.data = data;
        this.json = json;
    }

    @Operation(summary = "Read a gadget's data", description = "Fetches the gadget's data source on the server and "
            + "shapes the answer (select, map). The ETag is a hash of the value; If-None-Match gets 304 when it is unchanged.")
    @GetMapping(path = "/gadgetInstance/{id}/data", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> read(Actor actor, @PathVariable String id,
            @RequestHeader(name = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch) {
        GadgetData read = data.read(actor, id);
        Map<String, Object> links = new LinkedHashMap<>();
        links.put("self", Map.of("href", dataHref(id)));
        links.put("gadgetInstance", Map.of("href", gadgetHref(id)));
        links.putAll(data.links(actor, id, read.value()));
        // The tag covers the links too: a command offered for this data (06c) can change with no change of data.
        String etag = etag(json.writeValueAsString(read.value()) + json.writeValueAsString(links));
        if (ifNoneMatch != null && ifNoneMatch.contains(etag)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(etag).build();
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("@type", "GadgetData");
        body.put("gadgetInstance", Map.of("id", id, "href", gadgetHref(id)));
        Map<String, Object> source = new LinkedHashMap<>();
        source.put("@type", read.source().type());
        source.put("updateMode", read.source().updateMode().value());
        // Which endpoint this came from, so a host that just changed it knows whether the change has arrived.
        read.source().object("endpoint").map(endpoint -> endpoint.get("id"))
                .ifPresent(endpointId -> source.put("endpoint", Map.of("id", endpointId.asString())));
        body.put("dataSource", source);
        body.put("value", read.value());
        body.put("fetchedAt", read.fetchedAt().toString());
        body.put("_links", links);
        return ResponseEntity.ok().eTag(etag).body(body);
    }

    static String gadgetHref(String id) {
        return "/gadgetInstance/" + id;
    }

    /** Where a gadget's data is read. */
    public static String dataHref(String id) {
        return gadgetHref(id) + "/data";
    }

    /** A strong tag from the value's SHA-256, so equal data always has the same tag. */
    static String etag(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return "\"" + HexFormat.of().formatHex(hash, 0, 16) + "\"";
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is part of every Java platform", e);
        }
    }
}
