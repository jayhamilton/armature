package com.addf.backend.armature.identity.internal.web;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Role;
import com.addf.backend.armature.identity.Scope;
import com.addf.backend.armature.identity.internal.web.IdentityRepresentations.RoleAssignmentCreate;
import com.addf.backend.armature.identity.internal.web.IdentityRepresentations.RoleAssignmentResource;
import com.addf.backend.armature.identity.internal.web.SharingService.Share;
import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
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
 * {@code /roleAssignment}: sharing a board is creating one of these at board scope, unsharing is
 * deleting it (INC-01c3). Translates HTTP into {@link SharingService} calls and nothing else.
 * Assignments do not change once made, so there is no PATCH: to change someone's role, remove the
 * assignment and share again (SPEC-INC-01c3, decision 4).
 */
@PrimaryAdapter
@RestController
@CrossOrigin
@Tag(name = "Sharing", description = "Role assignments: who holds which role on which board")
@RequestMapping(path = "/roleAssignment", produces = MediaType.APPLICATION_JSON_VALUE)
public class RoleAssignmentController {

    private final SharingService sharing;
    private final QueryEngine queries;

    public RoleAssignmentController(SharingService sharing, QueryEngine queries) {
        this.sharing = sharing;
        this.queries = queries;
    }

    @Operation(summary = "List role assignments", description = "Assignments on the boards you may read. "
            + "Supports fields, filtering (for example scope.id=, user.id=, role.id=), sort, offset, and limit.")
    @ApiResponse(responseCode = "200", description = "OK. Each with the fields asked for.",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = RoleAssignmentResource.class))))
    @GetMapping
    public ResponseEntity<List<JsonNode>> list(Actor actor, @RequestParam MultiValueMap<String, String> query) {
        List<RoleAssignmentResource> all = sharing.visibleTo(actor).stream().map(RoleAssignmentController::resource).toList();
        return TmfResponses.page(queries.apply(all, QueryParameters.parse(query),
                IdentityRepresentations.ASSIGNMENT_ATTRIBUTES));
    }

    @Operation(summary = "Share a board", description = "Gives a member of the board's organization a board role "
            + "(board-viewer, board-editor, or board-owner). Needs board:share on the board.")
    @ApiResponse(responseCode = "201", description = "Created. Location names the new resource.", useReturnTypeSchema = true)
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RoleAssignmentResource> share(Actor actor, @RequestBody RoleAssignmentCreate request) {
        List<FieldProblem> problems = new ArrayList<>();
        Optional<Role> role = boardRole(request, problems);
        if (request.scope() == null || !SharingService.BOARD.equals(request.scope().referredType())) {
            problems.add(new FieldProblem("/scope/@referredType", "Only a Board can be shared."));
        } else if (request.scope().id() == null || request.scope().id().isBlank()) {
            problems.add(new FieldProblem("/scope/id", "Name the board to share."));
        }
        if (request.user() == null || request.user().id() == null || request.user().id().isBlank()) {
            problems.add(new FieldProblem("/user/id", "Name the person to share with. Find people with GET /user."));
        }
        if (!problems.isEmpty()) {
            throw new InvalidRequestException(problems);
        }
        RoleAssignmentResource created = resource(sharing.share(actor, request.scope().id(), request.user().id(),
                role.orElseThrow()));
        return ResponseEntity.created(URI.create(created.href())).body(created);
    }

    @Operation(summary = "Read a role assignment", description = "Supports fields.")
    @ApiResponse(responseCode = "200", description = "OK, with the fields asked for.",
            content = @Content(schema = @Schema(implementation = RoleAssignmentResource.class)))
    @GetMapping("/{id}")
    public ResponseEntity<JsonNode> read(Actor actor, @PathVariable String id,
            @RequestParam MultiValueMap<String, String> query) {
        return ResponseEntity.ok(queries.select(resource(sharing.one(actor, id)), QueryParameters.fieldsOnly(query),
                IdentityRepresentations.ASSIGNMENT_ATTRIBUTES));
    }

    @Operation(summary = "Unshare", description = "Needs board:share on the board, unless the assignment is your own.")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> unshare(Actor actor, @PathVariable String id) {
        sharing.unshare(actor, id);
        return ResponseEntity.noContent().build();
    }

    private static Optional<Role> boardRole(RoleAssignmentCreate request, List<FieldProblem> problems) {
        String id = request.role() == null ? null : request.role().id();
        Optional<Role> role = Arrays.stream(Role.values()).filter(candidate -> candidate.id().equals(id)).findFirst();
        if (role.isEmpty() || role.get().scope() != Scope.BOARD) {
            problems.add(new FieldProblem("/role/id",
                    "A board can be shared as board-viewer, board-editor, or board-owner."));
            return Optional.empty();
        }
        return role;
    }

    private static RoleAssignmentResource resource(Share share) {
        return IdentityRepresentations.assignment(share.stored(), share.holder(), SharingService.BOARD, share.boardHref());
    }
}
