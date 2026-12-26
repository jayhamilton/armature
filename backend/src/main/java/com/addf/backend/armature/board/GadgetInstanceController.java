package com.addf.backend.armature.board;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import com.addf.backend.armature.board.BoardRepresentations.GadgetInstanceResource;
import com.addf.backend.armature.board.BoardRepresentations.GadgetInstanceWrite;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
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
 * {@code /gadgetInstance}: every gadget placed on any board, as one collection, so a client can
 * ask for {@code ?board.id=...} or {@code ?@type=BarChartGadget} without walking boards. Each
 * instance is still saved as part of its board.
 */
@PrimaryAdapter
@RestController
@CrossOrigin
@Tag(name = "Gadget instances", description = "Gadgets placed on boards, TMF 630 style")
@RequestMapping(path = "/gadgetInstance", produces = MediaType.APPLICATION_JSON_VALUE)
public class GadgetInstanceController {

    private final BoardService boards;
    private final BoardLinks links;
    private final BoardRepresentations representations;
    private final QueryEngine queries;
    private final PatchStrategies patches;

    public GadgetInstanceController(BoardService boards, BoardRepresentations representations, QueryEngine queries,
            PatchStrategies patches, BoardLinks links) {
        this.links = links;
        this.boards = boards;
        this.representations = representations;
        this.queries = queries;
        this.patches = patches;
    }

    @Operation(summary = "List gadget instances", description = "Supports fields, filtering (for example "
            + "board.id), sort, offset, and limit.")
    @GetMapping
    public ResponseEntity<List<JsonNode>> list(Actor actor, @RequestParam MultiValueMap<String, String> query) {
        List<GadgetInstanceResource> all = boards.gadgetInstances(actor).stream().map(placed -> linked(actor, placed)).toList();
        return TmfResponses.page(queries.apply(all, QueryParameters.parse(query),
                BoardRepresentations.GADGET_ATTRIBUTES));
    }

    @Operation(summary = "Place a gadget on a board", description = "Names the board, row, and column; "
            + "order is the position in the column, last when omitted.")
    @ApiResponse(responseCode = "201", description = "Created. Location names the new resource.", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "200", description = "The same create again (the same id): the resource as it is.", useReturnTypeSchema = true)
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GadgetInstanceResource> create(Actor actor, @RequestHeader(name = IfMatch.HEADER, required = false) String ifMatch,
            @RequestBody GadgetInstanceWrite request) {
        List<FieldProblem> problems = new ArrayList<>();
        if (request.type() == null || request.type().isBlank()) {
            problems.add(new FieldProblem("/@type", "a gadget instance needs the gadget's @type."));
        }
        if (request.board() == null || request.board().id() == null) {
            problems.add(new FieldProblem("/board/id", "name the board to place the gadget on."));
        }
        if (request.row() == null || request.row().id() == null) {
            problems.add(new FieldProblem("/row/id", "name the row to place the gadget in."));
        }
        if (!problems.isEmpty()) {
            throw new InvalidRequestException(problems);
        }
        GadgetInstance gadget = new GadgetInstance(request.id(), request.type(), request.title(), request.row().id(),
                request.column() == null ? 0 : request.column(),
                request.order() == null ? Integer.MAX_VALUE : request.order(), request.properties());
        Created<BoardService.PlacedGadget> result = boards.addGadgetInstance(actor, request.board().id(), gadget,
                ExpectedVersion.from(IfMatch.parse(ifMatch)));
        BoardService.PlacedGadget placed = result.value();
        GadgetInstanceResource created = linked(actor, placed);
        return (result.isNew() ? ResponseEntity.created(URI.create(created.href())) : ResponseEntity.ok())
                .eTag(IfMatch.etag(placed.board().version())).body(created);
    }

    @Operation(summary = "Read a gadget instance", description = "Supports fields. The ETag is its board's version.")
    @GetMapping("/{id}")
    public ResponseEntity<JsonNode> read(Actor actor, @PathVariable String id, @RequestParam MultiValueMap<String, String> query) {
        BoardService.PlacedGadget placed = boards.gadgetInstance(actor, id);
        return ResponseEntity.ok().eTag(IfMatch.etag(placed.board().version()))
                .body(queries.select(linked(actor, placed), QueryParameters.fieldsOnly(query),
                        BoardRepresentations.GADGET_ATTRIBUTES));
    }

    @Operation(summary = "Change a gadget instance's title, properties, or position",
            description = "Move it by changing row.id, column, or order; the row must be on the same board. "
                    + "Needs If-Match with its board's ETag.")
    @PatchMapping(path = "/{id}", consumes = { PatchStrategy.MERGE_PATCH_JSON, PatchStrategy.JSON_PATCH_JSON })
    public ResponseEntity<GadgetInstanceResource> patch(Actor actor, @PathVariable String id,
            @RequestHeader(HttpHeaders.CONTENT_TYPE) String contentType, @RequestHeader(name = IfMatch.HEADER, required = false) String ifMatch,
            @RequestBody JsonNode patch) {
        ExpectedVersion expected = ExpectedVersion.from(IfMatch.required(ifMatch, "gadget instance"));
        BoardService.PlacedGadget current = boards.gadgetInstance(actor, id);
        expected.check(current.board());
        JsonNode patched = patches.apply(MediaType.parseMediaType(contentType),
                representations.tree(representations.gadget(current)), patch, BoardRepresentations.GADGET_EDITABLE);
        GadgetInstanceWrite edit = representations.readPatched(patched, GadgetInstanceWrite.class);
        if (edit.row() == null || edit.row().id() == null || edit.column() == null || edit.order() == null) {
            throw new InvalidRequestException(List.of(new FieldProblem("/row",
                    "row.id, column, and order cannot be removed; change them instead.")));
        }
        GadgetInstance changed = new GadgetInstance(id, current.gadget().type(), edit.title(), edit.row().id(),
                edit.column(), edit.order(), edit.properties());
        BoardService.PlacedGadget updated = boards.updateGadgetInstance(actor, changed,
                ExpectedVersion.of(current.board().version()));
        return ResponseEntity.ok().eTag(IfMatch.etag(updated.board().version())).body(linked(actor, updated));
    }

    @Operation(summary = "Remove a gadget instance from its board", description = "Honors If-Match when sent.")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(Actor actor, @PathVariable String id, @RequestHeader(name = IfMatch.HEADER, required = false) String ifMatch) {
        Board changed = boards.removeGadgetInstance(actor, id, ExpectedVersion.from(IfMatch.parse(ifMatch)));
        // The board's new version, so a client keeping a copy can send its next change (INC-01d1).
        return ResponseEntity.noContent().eTag(IfMatch.etag(changed.version())).build();
    }

    /** The gadget instance as this actor sees it: its representation with the links the actor may follow. */
    private GadgetInstanceResource linked(Actor actor, BoardService.PlacedGadget placed) {
        return representations.gadget(placed).withLinks(links.gadget(actor, placed.board(), placed.gadget()));
    }
}
