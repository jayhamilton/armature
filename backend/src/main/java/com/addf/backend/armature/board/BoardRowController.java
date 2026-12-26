package com.addf.backend.armature.board;

import java.net.URI;
import java.util.List;

import com.addf.backend.armature.board.BoardRepresentations.RowCreate;
import com.addf.backend.armature.board.BoardRepresentations.RowResource;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.problem.ResourceNotFoundException;
import com.addf.backend.armature.tmf.IfMatch;
import com.addf.backend.armature.tmf.PatchStrategies;
import com.addf.backend.armature.tmf.PatchStrategy;
import com.addf.backend.armature.tmf.QueryEngine;
import com.addf.backend.armature.tmf.QueryParameters;
import com.addf.backend.armature.tmf.TmfResponses;
import io.swagger.v3.oas.annotations.Operation;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * {@code /board/{boardId}/row}: the rows of one board. A row's columns list the gadget instances
 * in them; to move a gadget, patch the gadget instance, not the row.
 */
@PrimaryAdapter
@RestController
@CrossOrigin
@Tag(name = "Board rows", description = "Rows of a board, TMF 630 style")
@RequestMapping(path = "/board/{boardId}/row", produces = MediaType.APPLICATION_JSON_VALUE)
public class BoardRowController {

    private final BoardService boards;
    private final BoardRepresentations representations;
    private final QueryEngine queries;
    private final PatchStrategies patches;

    public BoardRowController(BoardService boards, BoardRepresentations representations, QueryEngine queries,
            PatchStrategies patches) {
        this.boards = boards;
        this.representations = representations;
        this.queries = queries;
        this.patches = patches;
    }

    @Operation(summary = "List a board's rows", description = "Supports fields, filtering, sort, offset, and limit.")
    @GetMapping
    public ResponseEntity<List<JsonNode>> list(Actor actor, @PathVariable String boardId,
            @RequestParam MultiValueMap<String, String> query) {
        Board board = boards.board(actor, boardId);
        List<RowResource> rows = board.rows().stream().map(row -> representations.row(board, row)).toList();
        return TmfResponses.page(queries.apply(rows, QueryParameters.parse(query), BoardRepresentations.ROW_ATTRIBUTES));
    }

    @Operation(summary = "Add a row at the bottom of a board", description = "Honors If-Match when sent.")
    @ApiResponse(responseCode = "201", description = "Created. Location names the new resource.", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "200", description = "The same create again (the same id): the resource as it is.", useReturnTypeSchema = true)
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RowResource> create(Actor actor, @PathVariable String boardId, @RequestHeader(name = IfMatch.HEADER, required = false) String ifMatch,
            @RequestBody RowCreate request) {
        Created<Board> result = boards.addRow(actor, boardId, new BoardRow(request.id(),
                RowLayout.parse(request.structure(), "/structure"),
                BoardRow.parseContentWidth(request.contentWidth(), "/contentWidth")), ExpectedVersion.from(IfMatch.parse(ifMatch)));
        Board board = result.value();
        BoardRow row = request.id() == null ? board.rows().getLast() : row(board, request.id().toLowerCase());
        RowResource created = representations.row(board, row);
        return (result.isNew() ? ResponseEntity.created(URI.create(created.href())) : ResponseEntity.ok())
                .eTag(IfMatch.etag(board.version())).body(created);
    }

    @Operation(summary = "Read a row", description = "Supports fields. The ETag is the board's version.")
    @GetMapping("/{rowId}")
    public ResponseEntity<JsonNode> read(Actor actor, @PathVariable String boardId, @PathVariable String rowId,
            @RequestParam MultiValueMap<String, String> query) {
        Board board = boards.board(actor, boardId);
        return ResponseEntity.ok().eTag(IfMatch.etag(board.version()))
                .body(queries.select(representations.row(board, row(board, rowId)),
                        QueryParameters.fieldsOnly(query), BoardRepresentations.ROW_ATTRIBUTES));
    }

    @Operation(summary = "Change a row's layout or width",
            description = "A row whose contentWidth is null or absent is as wide as the board's contentWidth says. Gadgets in columns the new layout lacks move to the bottom of its last column. "
                    + "Needs If-Match with the board's ETag.")
    @PatchMapping(path = "/{rowId}", consumes = { PatchStrategy.MERGE_PATCH_JSON, PatchStrategy.JSON_PATCH_JSON })
    public ResponseEntity<RowResource> patch(Actor actor, @PathVariable String boardId, @PathVariable String rowId,
            @RequestHeader(HttpHeaders.CONTENT_TYPE) String contentType, @RequestHeader(name = IfMatch.HEADER, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        ExpectedVersion expected = ExpectedVersion.from(IfMatch.required(ifMatch, "row"));
        Board board = boards.board(actor, boardId);
        expected.check(board);
        JsonNode current = representations.tree(representations.row(board, row(board, rowId)));
        JsonNode patched = patches.apply(MediaType.parseMediaType(contentType), current, patch,
                BoardRepresentations.ROW_EDITABLE);
        RowCreate edit = representations.readPatched(patched, RowCreate.class);
        Board changed = boards.changeRow(actor, boardId, rowId, RowLayout.parse(edit.structure(), "/structure"),
                BoardRow.parseContentWidth(edit.contentWidth(), "/contentWidth"),
                ExpectedVersion.of(board.version()));
        return ResponseEntity.ok().eTag(IfMatch.etag(changed.version()))
                .body(representations.row(changed, row(changed, rowId)));
    }

    @Operation(summary = "Remove a row and the gadget instances in it", description = "Honors If-Match when sent.")
    @DeleteMapping("/{rowId}")
    public ResponseEntity<Void> delete(Actor actor, @PathVariable String boardId, @PathVariable String rowId, @RequestHeader(name = IfMatch.HEADER, required = false) String ifMatch) {
        Board changed = boards.removeRow(actor, boardId, rowId, ExpectedVersion.from(IfMatch.parse(ifMatch)));
        // The board's new version, so a client keeping a copy can send its next change (INC-01d1).
        return ResponseEntity.noContent().eTag(IfMatch.etag(changed.version())).build();
    }

    private static BoardRow row(Board board, String rowId) {
        return board.row(rowId).orElseThrow(() -> new ResourceNotFoundException("row", rowId));
    }
}
