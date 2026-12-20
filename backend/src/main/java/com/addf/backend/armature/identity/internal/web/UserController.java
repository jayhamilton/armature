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
import com.addf.backend.armature.identity.internal.web.IdentityRepresentations.UserResource;
import com.addf.backend.armature.tmf.QueryEngine;
import com.addf.backend.armature.tmf.QueryParameters;
import com.addf.backend.armature.tmf.TmfResponses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import tools.jackson.databind.JsonNode;

/**
 * {@code /user}: the people in the caller's own organization, read only, so a person can find whom
 * to share a board with (INC-01c3). A board's {@code owner} reference points here.
 */
@PrimaryAdapter
@RestController
@CrossOrigin
@Tag(name = "Users", description = "People in your organization, read only")
@ApiResponse(responseCode = "4XX", description = "A problem (RFC 9457)",
        content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE))
@RequestMapping(path = "/user", produces = MediaType.APPLICATION_JSON_VALUE)
public class UserController {

    private final IdentityDirectory directory;
    private final QueryEngine queries;

    public UserController(IdentityDirectory directory, QueryEngine queries) {
        this.directory = directory;
        this.queries = queries;
    }

    @Operation(summary = "List the people in your organization",
            description = "Supports fields, filtering (for example email=), sort, offset, and limit.")
    @GetMapping
    public ResponseEntity<List<JsonNode>> list(Actor actor, @RequestParam MultiValueMap<String, String> query) {
        List<UserResource> all = directory.members(actor).stream().map(IdentityRepresentations::user).toList();
        return TmfResponses.page(queries.apply(all, QueryParameters.parse(query), IdentityRepresentations.USER_ATTRIBUTES));
    }

    @Operation(summary = "Read a person in your organization", description = "Supports fields.")
    @GetMapping("/{id}")
    public ResponseEntity<JsonNode> read(Actor actor, @PathVariable String id,
            @RequestParam MultiValueMap<String, String> query) {
        return ResponseEntity.ok(queries.select(IdentityRepresentations.user(directory.member(actor, id)),
                QueryParameters.fieldsOnly(query), IdentityRepresentations.USER_ATTRIBUTES));
    }
}
