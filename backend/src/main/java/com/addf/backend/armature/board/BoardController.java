package com.addf.backend.armature.board;

import java.net.URI;
import java.util.List;
import java.util.stream.IntStream;

import com.addf.backend.armature.board.BoardRepresentations.BoardCreate;
import com.addf.backend.armature.board.BoardRepresentations.BoardResource;
import com.addf.backend.armature.identity.Actor;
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
 * {@code /board}: boards as TMF 630 resources. Translates HTTP into {@link BoardService} calls and
 * nothing else; querying and patching come from the {@code tmf} module, errors from {@code problem}.
 */
@PrimaryAdapter
@RestController
@CrossOrigin
@Tag(name = "Boards", description = "Boards, TMF 630 style")
@RequestMapping(path = "/board", produces = MediaType.APPLICATION_JSON_VALUE)
public class BoardController {

    private final BoardService boards;
    private final BoardLinks links;
    private final BoardRepresentations representations;
    private final QueryEngine queries;
    private final PatchStrategies patches;

    public BoardController(BoardService boards, BoardRepresentations representations, QueryEngine queries,
            PatchStrategies patches, BoardLinks links) {
        this.links = links;
        this.boards = boards;
        this.representations = representations;
        this.queries = queries;
        this.patches = patches;
    }

    @Operation(summary = "List boards", description = "Supports fields, filtering, sort, offset, and limit.")
    @GetMapping
    public ResponseEntity<List<JsonNode>> list(Actor actor, @RequestParam MultiValueMap<String, String> query) {
        List<BoardResource> all = boards.boards(actor).stream().map(board -> linked(actor, board)).toList();
        return TmfResponses.page(queries.apply(all, QueryParameters.parse(query),
                BoardRepresentations.BOARD_ATTRIBUTES));
    }

    @Operation(summary = "Create a board", description = "The board starts in the DRAFT state. A client may choose its id (a UUID); "
            + "sending the same create again answers 200 with the board as it is.")
    @ApiResponse(responseCode = "201", description = "Created. Location names the new resource.", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "200", description = "The same create again (the same id): the resource as it is.", useReturnTypeSchema = true)
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BoardResource> create(Actor actor, @RequestBody BoardCreate request) {
        List<BoardRow> rows = request.rows() == null ? List.of()
                : IntStream.range(0, request.rows().size())
                        .mapToObj(index -> new BoardRow(request.rows().get(index).id(),
                                RowLayout.parse(request.rows().get(index).structure(), "/rows/" + index + "/structure"),
                                BoardRow.parseContentWidth(request.rows().get(index).contentWidth(),
                                        "/rows/" + index + "/contentWidth")))
                        .toList();
        BoardDetails details = new BoardDetails(request.title(), request.description(), request.icon(),
                request.contentWidth());
        Created<Board> result = boards.create(actor, request.id(), details, rows);
        Board board = result.value();
        BoardResource created = linked(actor, board);
        // A create repeated with the same id made nothing: 200 with the board as it is.
        return (result.isNew() ? ResponseEntity.created(URI.create(created.href())) : ResponseEntity.ok())
                .eTag(IfMatch.etag(board.version())).body(created);
    }

    @Operation(summary = "Read a board", description = "Supports fields. The ETag is the board's version; "
            + "send it back in If-Match to change the board.")
    @GetMapping("/{id}")
    public ResponseEntity<JsonNode> read(Actor actor, @PathVariable String id, @RequestParam MultiValueMap<String, String> query) {
        Board board = boards.board(actor, id);
        return ResponseEntity.ok().eTag(IfMatch.etag(board.version()))
                .body(queries.select(linked(actor, board), QueryParameters.fieldsOnly(query),
                        BoardRepresentations.BOARD_ATTRIBUTES));
    }

    @Operation(summary = "Change a board's title, description, icon, or content width",
            description = "application/merge-patch+json or application/json-patch+json, with If-Match "
                    + "(required). Rows change through their own resource.")
    @PatchMapping(path = "/{id}", consumes = { PatchStrategy.MERGE_PATCH_JSON, PatchStrategy.JSON_PATCH_JSON })
    public ResponseEntity<BoardResource> patch(Actor actor, @PathVariable String id,
            @RequestHeader(HttpHeaders.CONTENT_TYPE) String contentType, @RequestHeader(name = IfMatch.HEADER, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        ExpectedVersion expected = ExpectedVersion.from(IfMatch.required(ifMatch, "board"));
        Board current = boards.board(actor, id);
        expected.check(current);
        JsonNode patched = patches.apply(MediaType.parseMediaType(contentType),
                representations.tree(representations.board(current)), patch, BoardRepresentations.BOARD_EDITABLE);
        // Save only over the version the patch was applied to.
        Board changed = boards.describe(actor, id, representations.readPatched(patched, BoardDetails.class),
                ExpectedVersion.of(current.version()));
        return ResponseEntity.ok().eTag(IfMatch.etag(changed.version())).body(linked(actor, changed));
    }

    @Operation(summary = "Publish, discard, lock, unlock, or archive a board",
            description = "A lifecycle transition (SPEC-INC-02). No body; If-Match is required. The board's "
                    + "arm: links say which transitions the caller may take now.")
    @PostMapping("/{id}/{transition:publish|discard|lock|unlock|archive}")
    public ResponseEntity<BoardResource> transition(Actor actor, @PathVariable String id,
            @PathVariable String transition, @RequestHeader(name = IfMatch.HEADER, required = false) String ifMatch) {
        ExpectedVersion expected = ExpectedVersion.from(IfMatch.required(ifMatch, "board"));
        BoardEvent event = BoardEvent.fromPath(transition).orElseThrow();
        Board changed = boards.transition(actor, id, event, expected);
        return ResponseEntity.ok().eTag(IfMatch.etag(changed.version())).body(linked(actor, changed));
    }

    /** The board as this actor sees it: its representation with the links the actor may follow. */
    private BoardResource linked(Actor actor, Board board) {
        return representations.board(board).withLinks(links.board(actor, board));
    }

    @Operation(summary = "Delete a board", description = "Honors If-Match when sent.")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(Actor actor, @PathVariable String id, @RequestHeader(name = IfMatch.HEADER, required = false) String ifMatch) {
        boards.delete(actor, id, ExpectedVersion.from(IfMatch.parse(ifMatch)));
        return ResponseEntity.noContent().build();
    }
}
