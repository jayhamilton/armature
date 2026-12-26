package com.addf.backend.armature.identity.internal.web;

import java.util.List;

import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.internal.web.IdentityRepresentations.RoleResource;
import com.addf.backend.armature.tmf.QueryEngine;
import com.addf.backend.armature.tmf.QueryParameters;
import com.addf.backend.armature.tmf.TmfResponses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import tools.jackson.databind.JsonNode;

/**
 * {@code /role}: every role with its scope and permissions, read only, straight from the
 * {@code Role} enum, so a person sharing a board can pick one (INC-01c3). Changing what a role
 * grants is administration, later.
 */
@PrimaryAdapter
@RestController
@CrossOrigin
@Tag(name = "Roles", description = "Roles and their permissions, read only")
@RequestMapping(path = "/role", produces = MediaType.APPLICATION_JSON_VALUE)
public class RoleController {

    private final IdentityDirectory directory;
    private final QueryEngine queries;

    public RoleController(IdentityDirectory directory, QueryEngine queries) {
        this.directory = directory;
        this.queries = queries;
    }

    @Operation(summary = "List roles", description = "Supports fields, filtering (for example scope=board), sort, "
            + "offset, and limit.")
    @ApiResponse(responseCode = "200", description = "OK. Each with the fields asked for.",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = RoleResource.class))))
    @GetMapping
    public ResponseEntity<List<JsonNode>> list(Actor actor, @RequestParam MultiValueMap<String, String> query) {
        List<RoleResource> all = directory.roles().stream().map(IdentityRepresentations::role).toList();
        return TmfResponses.page(queries.apply(all, QueryParameters.parse(query), IdentityRepresentations.ROLE_ATTRIBUTES));
    }

    @Operation(summary = "Read a role", description = "Supports fields.")
    @ApiResponse(responseCode = "200", description = "OK, with the fields asked for.",
            content = @Content(schema = @Schema(implementation = RoleResource.class)))
    @GetMapping("/{id}")
    public ResponseEntity<JsonNode> read(Actor actor, @PathVariable String id,
            @RequestParam MultiValueMap<String, String> query) {
        return ResponseEntity.ok(queries.select(IdentityRepresentations.role(directory.role(id)),
                QueryParameters.fieldsOnly(query), IdentityRepresentations.ROLE_ATTRIBUTES));
    }
}
