package com.addf.backend.armature.capability;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.addf.backend.armature.identity.Actor;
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
 * A capability's MCP tools over HTTP (SPEC-INC-07, 07b): {@code GET /capability/{id}/tool} lists every tool its
 * servers list now, with the name the assistant would call it by, whether it only reads, and whether the assistant
 * is offered it (and why not), so an administrator can see what a manifest's {@code tools} filter and trust level
 * do before anyone asks the assistant.
 */
@PrimaryAdapter
@RestController
@CrossOrigin
@Tag(name = "Capabilities", description = "Services described by a manifest, and what they contribute")
@ApiResponse(responseCode = "4XX", description = "A problem (RFC 9457)",
        content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE))
public class CapabilityToolController {

    static final Set<String> ATTRIBUTES = Set.of("id", "href", "@type", "name", "server", "title", "description",
            "readOnly", "app", "offered", "why");

    private final CapabilityRegistry registry;
    private final CapabilityTools tools;
    private final QueryEngine queries;

    public CapabilityToolController(CapabilityRegistry registry, CapabilityTools tools, QueryEngine queries) {
        this.registry = registry;
        this.tools = tools;
        this.queries = queries;
    }

    @Operation(summary = "List a capability's MCP tools", description = "Every tool its MCP servers list now: id is the "
            + "name the assistant calls it by, name is the server's own, offered says whether the assistant gets it "
            + "and why says why not. Empty for a capability with no MCP server. Supports fields, filtering (for "
            + "example offered=true), sort, offset, and limit.")
    @GetMapping(path = "/capability/{id}/tool", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<JsonNode>> list(Actor actor, @PathVariable String id,
            @RequestParam MultiValueMap<String, String> query) {
        List<Map<String, Object>> all = tools.listed(registry.capability(id)).stream().map(CapabilityToolController::resource)
                .toList();
        return TmfResponses.page(queries.apply(all, QueryParameters.parse(query), ATTRIBUTES));
    }

    @Operation(summary = "Read one of a capability's MCP tools", description = "By the name the assistant calls it by. "
            + "Supports fields.")
    @GetMapping(path = "/capability/{id}/tool/{tool}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<JsonNode> read(Actor actor, @PathVariable String id, @PathVariable String tool,
            @RequestParam MultiValueMap<String, String> query) {
        Map<String, Object> found = tools.listed(registry.capability(id)).stream()
                .filter(each -> each.name().equals(tool)).findFirst().map(CapabilityToolController::resource)
                .orElseThrow(() -> new ResourceNotFoundException("tool", tool));
        return ResponseEntity.ok(queries.select(found, QueryParameters.fieldsOnly(query), ATTRIBUTES));
    }

    private static Map<String, Object> resource(CapabilityTools.OfferedTool offered) {
        Map<String, Object> resource = new LinkedHashMap<>();
        resource.put("id", offered.name());
        resource.put("href", CapabilityRepresentations.href(offered.capability()) + "/tool/" + offered.name());
        resource.put("@type", "CapabilityTool");
        resource.put("name", offered.tool().name());
        resource.put("server", offered.server());
        resource.put("title", offered.tool().title());
        resource.put("description", offered.tool().description());
        resource.put("readOnly", offered.tool().readOnly());
        resource.put("app", offered.tool().appResource());
        resource.put("offered", offered.offered());
        resource.put("why", offered.why());
        return resource;
    }
}
