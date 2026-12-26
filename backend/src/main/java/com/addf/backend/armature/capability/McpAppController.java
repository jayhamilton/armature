package com.addf.backend.armature.capability;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * MCP App gadgets over HTTP (SPEC-INC-07, 07c): the {@code arm:app} a drawn gadget's data offers, and the tool calls
 * its view makes through {@code arm:app-tool}. Translates HTTP into {@link CapabilityApps} and nothing else.
 */
@PrimaryAdapter
@RestController
@CrossOrigin
@Tag(name = "MCP Apps", description = "Gadgets drawn by a capability's own MCP App")
@ApiResponse(responseCode = "4XX", description = "A problem (RFC 9457)",
        content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE))
public class McpAppController {

    private final CapabilityApps apps;
    private final JsonMapper json;

    public McpAppController(CapabilityApps apps, JsonMapper json) {
        this.apps = apps;
        this.json = json;
    }

    @Operation(summary = "Read the app that draws a gadget", description = "For a gadget drawn by a capability's MCP "
            + "App: the view's HTML with a content security policy first, the capability's trust level, the origins the "
            + "view may reach, and the JSON-RPC methods a host should pass on from it. The view's data is the gadget's "
            + "data (arm:data). Offers arm:app-tool when the trust level lets the view call tools.")
    @GetMapping(path = "/gadgetInstance/{id}/app", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> read(Actor actor, @PathVariable String id) {
        CapabilityApps.App app = apps.app(actor, id);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("@type", "McpApp");
        body.put("href", CapabilityApps.href(id));
        body.put("capability", app.capability());
        body.put("trust", app.trust().value());
        body.put("server", app.server());
        body.put("tool", app.tool());
        body.put("resourceUri", app.resourceUri());
        body.put("html", app.html());
        body.put("csp", app.csp());
        body.put("origins", app.origins());
        body.put("allowedMethods", app.allowedMethods());
        Map<String, Object> links = new LinkedHashMap<>();
        links.put("self", Map.of("href", CapabilityApps.href(id)));
        links.put("arm:gadgetInstance", Map.of("href", "/gadgetInstance/" + id));
        links.put("arm:data", Map.of("href", "/gadgetInstance/" + id + "/data"));
        if (app.allowedMethods().contains("tools/call")) {
            links.put("arm:app-tool", Map.of("href", CapabilityApps.href(id) + "/tool", "title", "Call a tool for the app"));
        }
        body.put("_links", links);
        return ResponseEntity.ok(body);
    }

    @Operation(summary = "Call a tool for a gadget's app", description = "Body: { name, arguments }, the name as the "
            + "app's server knows it. Allowed only as far as the capability's trust level allows (limited: its own "
            + "server's read only tools that its tools filter includes; trusted: also tools that change things, for "
            + "people who may edit the board). Answers the MCP CallToolResult, for the host to hand the view.")
    @PostMapping(path = "/gadgetInstance/{id}/app/tool", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> callTool(Actor actor, @PathVariable String id, @RequestBody JsonNode call) {
        JsonNode name = call.get("name");
        JsonNode arguments = call.get("arguments");
        if (name == null || !name.isString() || name.asString().isBlank()) {
            throw new InvalidRequestException(List.of(new FieldProblem("/name", "is required: the tool's name.")));
        }
        if (arguments != null && !arguments.isNull() && !arguments.isObject()) {
            throw new InvalidRequestException(List.of(new FieldProblem("/arguments", "must be an object.")));
        }
        Map<String, Object> values = new LinkedHashMap<>();
        if (arguments != null && arguments.isObject()) {
            arguments.properties().forEach(member -> values.put(member.getKey(),
                    json.treeToValue(member.getValue(), Object.class)));
        }
        return ResponseEntity.ok(CapabilityApps.callToolResult(apps.callTool(actor, id, name.asString(), values)));
    }
}
