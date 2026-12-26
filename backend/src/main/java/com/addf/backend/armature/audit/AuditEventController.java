package com.addf.backend.armature.audit;

import java.util.List;
import java.util.Map;

import com.addf.backend.armature.identity.Actor;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * {@code /auditEvent}: the audit trail, read only (SPEC-INC-10, 10a). Entries are made by Armature as requests end;
 * there is no way to add, change, or remove one through the API.
 */
@PrimaryAdapter
@RestController
@Tag(name = "Audit", description = "Who did what, and whether it was allowed")
@ApiResponse(responseCode = "4XX", description = "A problem (RFC 9457)",
        content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE))
class AuditEventController {

    private final AuditTrail trail;
    private final QueryEngine queries;

    AuditEventController(AuditTrail trail, QueryEngine queries) {
        this.trail = trail;
        this.queries = queries;
    }

    @Operation(summary = "Read the audit trail", description = "Your organization's entries, newest first (every "
            + "organization's for a Platform Admin). Needs audit:read. Supports fields, filtering (for example "
            + "action=board.lock, outcome=refused, actor.id=..., occurredAt.gt=...), sort, offset, and limit.")
    @GetMapping(path = "/auditEvent", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<List<JsonNode>> list(Actor actor, @RequestParam MultiValueMap<String, String> query) {
        return TmfResponses.page(queries.apply(trail.readable(actor), QueryParameters.parse(query),
                AuditTrail.ATTRIBUTES));
    }

    @Operation(summary = "Read one audit entry", description = "Needs audit:read in the entry's organization.")
    @GetMapping(path = "/auditEvent/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<JsonNode> read(Actor actor, @PathVariable String id,
            @RequestParam MultiValueMap<String, String> query) {
        Map<String, Object> entry = trail.read(actor, id);
        return ResponseEntity.ok(queries.select(entry, QueryParameters.fieldsOnly(query), AuditTrail.ATTRIBUTES));
    }
}
