package com.addf.backend.armature.capability;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

import com.addf.backend.armature.capability.CapabilityRepresentations.CapabilityResource;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.tmf.QueryEngine;
import com.addf.backend.armature.tmf.QueryParameters;
import com.addf.backend.armature.tmf.TmfResponses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * Capabilities over HTTP (SPEC-INC-06, 06a): {@code /capability}. Translates HTTP into
 * {@link CapabilityRegistry} calls and nothing else.
 */
@PrimaryAdapter
@RestController
@CrossOrigin
@Tag(name = "Capabilities", description = "Services described by a manifest, and what they contribute")
public class CapabilityController {

    private final CapabilityRegistry registry;
    private final CapabilityLinks links;
    private final QueryEngine queries;

    public CapabilityController(CapabilityRegistry registry, CapabilityLinks links, QueryEngine queries) {
        this.registry = registry;
        this.links = links;
        this.queries = queries;
    }

    @Operation(summary = "List capabilities", description = "Every registered capability, by id, with its state and "
            + "how many of each contribution it has. Supports fields, filtering, sort, offset, and limit. For someone "
            + "who may register a capability, the Link header offers arm:register.")
    @ApiResponse(responseCode = "200", description = "OK. Each with the fields asked for.",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = CapabilityResource.class))))
    @GetMapping(path = "/capability", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<JsonNode>> list(Actor actor, @RequestParam MultiValueMap<String, String> query) {
        List<CapabilityResource> all = registry.capabilities().stream().map(capability -> linked(actor, capability)).toList();
        ResponseEntity<List<JsonNode>> page = TmfResponses.page(queries.apply(all, QueryParameters.parse(query),
                CapabilityRepresentations.ATTRIBUTES));
        if (!registry.mayManage(actor)) {
            return page;
        }
        // A JSON array has no _links, so the collection's own link travels in the Link header (RFC 8288, SPEC-INC-10,
        // 10c): a host shows its Register form only when it is there.
        return ResponseEntity.status(page.getStatusCode()).headers(page.getHeaders())
                .header(HttpHeaders.LINK, "</capability>; rel=\"arm:register\"; title=\"Register a capability\"")
                .body(page.getBody());
    }

    @Operation(summary = "Read a capability", description = "Its manifest, state, and why its last activation failed, "
            + "if it did. Supports fields.")
    @ApiResponse(responseCode = "200", description = "OK, with the fields asked for.",
            content = @Content(schema = @Schema(implementation = CapabilityResource.class)))
    @GetMapping(path = "/capability/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<JsonNode> read(Actor actor, @PathVariable String id,
            @RequestParam MultiValueMap<String, String> query) {
        return ResponseEntity.ok(queries.select(linked(actor, registry.capability(id)), QueryParameters.fieldsOnly(query),
                CapabilityRepresentations.ATTRIBUTES));
    }

    @Operation(summary = "Register a capability", description = "The body is the manifest (capability-manifest.v1). "
            + "It is checked whole and refused with every problem at once, or registered INACTIVE. Help pages must be "
            + "inline. Needs capability:manage.")
    @ApiResponse(responseCode = "201", description = "Created. Location names the new resource.", useReturnTypeSchema = true)
    @PostMapping(path = "/capability", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CapabilityResource> register(Actor actor, @RequestBody JsonNode manifest) {
        CapabilityResource created = linked(actor, registry.register(actor, manifest));
        return ResponseEntity.created(URI.create(created.href())).body(created);
    }

    @Operation(summary = "Upgrade a capability", description = "The body is the new manifest, with the same id. It is "
            + "checked as a registration is, and the capability returns to INACTIVE unless it is DISABLED. Needs "
            + "capability:manage.")
    @PutMapping(path = "/capability/{id}/manifest", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CapabilityResource> upgrade(Actor actor, @PathVariable String id, @RequestBody JsonNode manifest) {
        return ResponseEntity.ok(linked(actor, registry.upgrade(actor, id, manifest)));
    }

    @Operation(summary = "Activate a capability now", description = "No body. Offered as arm:activate while INACTIVE.")
    @PostMapping(path = "/capability/{id}/activate", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CapabilityResource> activate(Actor actor, @PathVariable String id) {
        return change(actor, id, registry::activate);
    }

    @Operation(summary = "Retry a failed activation", description = "No body. Offered as arm:retry while FAILED.")
    @PostMapping(path = "/capability/{id}/retry", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CapabilityResource> retry(Actor actor, @PathVariable String id) {
        return change(actor, id, registry::retry);
    }

    @Operation(summary = "Disable a capability", description = "No body. Its contributions go; gadgets already on "
            + "boards stay and say why they have no data. Offered as arm:disable.")
    @PostMapping(path = "/capability/{id}/disable", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CapabilityResource> disable(Actor actor, @PathVariable String id) {
        return change(actor, id, registry::disable);
    }

    @Operation(summary = "Enable a disabled capability", description = "No body. Back to INACTIVE. Offered as arm:enable.")
    @PostMapping(path = "/capability/{id}/enable", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CapabilityResource> enable(Actor actor, @PathVariable String id) {
        return change(actor, id, registry::enable);
    }

    @Operation(summary = "Remove a capability", description = "Only while it is not activating or active; offered as "
            + "arm:unregister. Needs capability:manage.")
    @DeleteMapping(path = "/capability/{id}")
    public ResponseEntity<Void> unregister(Actor actor, @PathVariable String id) {
        registry.unregister(actor, id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Read a capability's settings", description = "Its declared settings in the dynamic form's "
            + "property shape, each value as it is now, and the values by key. Offered as arm:configuration. Needs "
            + "capability:manage.")
    @GetMapping(path = "/capability/{id}/configuration", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> settings(Actor actor, @PathVariable String id) {
        return ResponseEntity.ok(settings(registry.settings(actor, id)));
    }

    @Operation(summary = "Change a capability's settings", description = "A JSON merge patch of values by key: a "
            + "value sets the setting, null returns it to its default. Each value must fit its setting. Needs "
            + "capability:manage.")
    @PatchMapping(path = "/capability/{id}/configuration", consumes = { "application/merge-patch+json",
            MediaType.APPLICATION_JSON_VALUE }, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> configure(Actor actor, @PathVariable String id,
            @RequestBody Map<String, Object> patch) {
        return ResponseEntity.ok(settings(registry.configure(actor, id, patch)));
    }

    private static Map<String, Object> settings(Capability capability) {
        CapabilityManifest.Configuration configuration = capability.manifest().contributes().configuration();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("@type", "CapabilityConfiguration");
        body.put("capability", Map.of("id", capability.id(), "href", CapabilityRepresentations.href(capability.id())));
        body.put("title", configuration == null ? capability.manifest().displayName() : configuration.title());
        body.put("properties", CapabilitySettings.current(capability));
        body.put("values", CapabilitySettings.effective(capability));
        body.put("_links", Map.of("self", Map.of("href", CapabilityRepresentations.href(capability.id()) + "/configuration")));
        return body;
    }

    private ResponseEntity<CapabilityResource> change(Actor actor, String id,
            BiFunction<Actor, String, Capability> change) {
        return ResponseEntity.ok(linked(actor, change.apply(actor, id)));
    }

    private CapabilityResource linked(Actor actor, Capability capability) {
        return CapabilityRepresentations.resource(capability, links.capability(actor, capability));
    }
}
