package com.addf.backend.armature.board;

import java.net.URI;
import java.util.List;

import com.addf.backend.armature.board.BoardCompositionRepresentations.BoardCompositionResource;
import com.addf.backend.armature.board.BoardCompositionRepresentations.CompositionCreate;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import com.addf.backend.armature.tmf.IfMatch;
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
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * {@code /boardComposition}: a proposed new shape for a board, as a TMF 630 task resource
 * (SPEC-INC-03, 03a). Translates HTTP into {@link BoardCompositionService} calls and nothing else.
 */
@PrimaryAdapter
@RestController
@CrossOrigin
@Tag(name = "Board compositions", description = "Proposed boards, shown as a diff, applied in one step, undoable")
@RequestMapping(path = "/boardComposition", produces = MediaType.APPLICATION_JSON_VALUE)
public class BoardCompositionController {

    private final BoardCompositionService compositions;
    private final BoardCompositionLinks links;
    private final QueryEngine queries;

    public BoardCompositionController(BoardCompositionService compositions, BoardCompositionLinks links,
            QueryEngine queries) {
        this.compositions = compositions;
        this.links = links;
        this.queries = queries;
    }

    @Operation(summary = "List your compositions", description = "Newest first. Supports fields, filtering, "
            + "sort, offset, and limit.")
    @ApiResponse(responseCode = "200", description = "OK. Each with the fields asked for.",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = BoardCompositionResource.class))))
    @GetMapping
    public ResponseEntity<List<JsonNode>> list(Actor actor, @RequestParam MultiValueMap<String, String> query) {
        List<BoardCompositionResource> all = compositions.compositions(actor).stream()
                .map(composition -> linked(actor, composition)).toList();
        return TmfResponses.page(queries.apply(all, QueryParameters.parse(query), BoardCompositionRepresentations.ATTRIBUTES));
    }

    @Operation(summary = "Propose a board", description = "The whole board proposed, for an existing board "
            + "(board.id) or a new one (no board). The composition starts PROPOSED with its diff in changes; "
            + "nothing changes on the board until it is applied.")
    @ApiResponse(responseCode = "201", description = "Created. Location names the new resource.", useReturnTypeSchema = true)
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BoardCompositionResource> propose(Actor actor, @RequestBody CompositionCreate request) {
        if (request.proposal() == null) {
            throw new InvalidRequestException(List.of(new FieldProblem("/proposal", "a composition needs a proposal.")));
        }
        String boardId = request.board() == null ? null : request.board().id();
        BoardComposition composition = compositions.propose(actor, boardId, request.proposal());
        BoardCompositionResource created = linked(actor, composition);
        return ResponseEntity.created(URI.create(created.href())).eTag(IfMatch.etag(composition.version())).body(created);
    }

    @Operation(summary = "Read a composition", description = "Supports fields. Only its author can read it.")
    @ApiResponse(responseCode = "200", description = "OK, with the fields asked for.",
            content = @Content(schema = @Schema(implementation = BoardCompositionResource.class)))
    @GetMapping("/{id}")
    public ResponseEntity<JsonNode> read(Actor actor, @PathVariable String id,
            @RequestParam MultiValueMap<String, String> query) {
        BoardComposition composition = compositions.composition(actor, id);
        return ResponseEntity.ok().eTag(IfMatch.etag(composition.version()))
                .body(queries.select(linked(actor, composition), QueryParameters.fieldsOnly(query),
                        BoardCompositionRepresentations.ATTRIBUTES));
    }

    @Operation(summary = "Apply, reject, or undo a composition", description = "No body. The composition's "
            + "arm: links say which the caller may take now; its state is the precondition, so no If-Match.")
    @PostMapping("/{id}/{transition:apply|reject|undo}")
    public ResponseEntity<BoardCompositionResource> transition(Actor actor, @PathVariable String id,
            @PathVariable String transition) {
        BoardComposition changed = switch (CompositionEvent.fromPath(transition).orElseThrow()) {
            case APPLY -> compositions.apply(actor, id);
            case REJECT -> compositions.reject(actor, id);
            case UNDO -> compositions.undo(actor, id);
        };
        return ResponseEntity.ok().eTag(IfMatch.etag(changed.version())).body(linked(actor, changed));
    }

    private BoardCompositionResource linked(Actor actor, BoardComposition composition) {
        return BoardCompositionRepresentations.resource(composition, links.composition(actor, composition));
    }
}
