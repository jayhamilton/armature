package com.addf.backend.armature.agent;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.addf.backend.armature.problem.ResourceNotFoundException;
import com.addf.backend.armature.tmf.QueryEngine;
import com.addf.backend.armature.tmf.QueryParameters;
import com.addf.backend.armature.tmf.TmfResponses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * The gadget library over HTTP (SPEC-INC-06, 06b): {@code GET /gadgetType} lists every type a board can hold,
 * built in and contributed, in the shape of the hosts' {@code library.json} entries plus {@code id},
 * {@code href}, and {@code @type}. A host connected to the server adds the contributed ones to its library.
 */
@PrimaryAdapter
@RestController
@CrossOrigin
@Tag(name = "Gadget types", description = "The gadget library: built in types and the ones capabilities contribute")
@ApiResponse(responseCode = "4XX", description = "A problem (RFC 9457)",
        content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE))
public class GadgetTypeController {

    static final Set<String> ATTRIBUTES = Set.of("id", "href", "@type", "componentType", "type", "capability", "title",
            "subtitle", "description", "semanticTypes", "icon", "tags", "helpTopic", "dataSource", "propertyPages",
            "instanceId");

    private final GadgetLibrary library;
    private final QueryEngine queries;

    public GadgetTypeController(GadgetLibrary library, QueryEngine queries) {
        this.library = library;
        this.queries = queries;
    }

    @Operation(summary = "List gadget types", description = "Built in types first, then contributed ones. A "
            + "contributed type has its own type name and capability, componentType names the element that draws "
            + "it, and dataSource is what a new gadget of the type reads. Supports fields, filtering (for example "
            + "capability=fiber), sort, offset, and limit.")
    @GetMapping(path = "/gadgetType", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<JsonNode>> list(@RequestParam MultiValueMap<String, String> query) {
        List<Map<String, Object>> types = library.rawEntries().stream().map(GadgetTypeController::resource).toList();
        return TmfResponses.page(queries.apply(types, QueryParameters.parse(query), ATTRIBUTES));
    }

    @Operation(summary = "Read a gadget type", description = "By its type name: a built in componentType or a "
            + "contributed type. Supports fields.")
    @GetMapping(path = "/gadgetType/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<JsonNode> read(@PathVariable String id, @RequestParam MultiValueMap<String, String> query) {
        Map<String, Object> entry = library.rawEntries().stream()
                .filter(each -> id.equals(each.getOrDefault("type", each.get("componentType")))).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("gadget type", id));
        return ResponseEntity.ok(queries.select(resource(entry), QueryParameters.fieldsOnly(query), ATTRIBUTES));
    }

    private static Map<String, Object> resource(Map<String, Object> entry) {
        Map<String, Object> resource = new LinkedHashMap<>();
        String id = String.valueOf(entry.getOrDefault("type", entry.get("componentType")));
        resource.put("id", id);
        resource.put("href", "/gadgetType/" + id);
        resource.put("@type", "GadgetType");
        resource.putAll(entry);
        return resource;
    }
}
