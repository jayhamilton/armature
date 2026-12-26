package com.addf.backend.armature.answer;

import java.net.URI;
import java.util.List;

import com.addf.backend.armature.answer.PinnedAnswerRepresentations.PinRequest;
import com.addf.backend.armature.answer.PinnedAnswerRepresentations.PinnedAnswerResource;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.problem.ResourceNotFoundException;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * Pinning answers and reading pinned answers (SPEC-INC-05, 05b): {@code POST /answer/{id}/pin} and
 * {@code /pinnedAnswer}. Translates HTTP into {@link PinnedAnswerService} and
 * {@link PinnedAnswerRefresher} calls and nothing else.
 */
@PrimaryAdapter
@RestController
@CrossOrigin
@Tag(name = "Pinned answers", description = "Answers pinned to boards as gadgets, kept current")
public class PinnedAnswerController {

    private final PinnedAnswerService pinnedAnswers;
    private final PinnedAnswerRefresher refresher;
    private final PinnedAnswerLinks links;
    private final QueryEngine queries;

    public PinnedAnswerController(PinnedAnswerService pinnedAnswers, PinnedAnswerRefresher refresher,
            PinnedAnswerLinks links, QueryEngine queries) {
        this.pinnedAnswers = pinnedAnswers;
        this.refresher = refresher;
        this.links = links;
        this.queries = queries;
    }

    @Operation(summary = "Pin an answer to a board", description = "Puts the answer's gadget on the board in a new "
            + "one column row and keeps the answer current. The body names the board; without one, the board last "
            + "pinned to, else a new 'Pinned answers' board. Needs answer:pin on the board. An answer is pinned once.")
    @ApiResponse(responseCode = "201", description = "Created. Location names the new resource.", useReturnTypeSchema = true)
    @PostMapping(path = "/answer/{id}/pin", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PinnedAnswerResource> pin(Actor actor, @PathVariable String id,
            @RequestBody(required = false) PinRequest request) {
        String boardId = request == null || request.board() == null ? null : request.board().id();
        PinnedAnswer pinned = pinnedAnswers.pin(actor, id, boardId);
        PinnedAnswerResource created = linked(actor, pinned);
        return ResponseEntity.created(URI.create(created.href())).body(created);
    }

    @Operation(summary = "List your pinned answers", description = "Newest first. Supports fields, filtering, sort, "
            + "offset, and limit.")
    @ApiResponse(responseCode = "200", description = "OK. Each with the fields asked for.",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = PinnedAnswerResource.class))))
    @GetMapping(path = "/pinnedAnswer", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<JsonNode>> list(Actor actor, @RequestParam MultiValueMap<String, String> query) {
        List<PinnedAnswerResource> all = pinnedAnswers.pinnedAnswers(actor).stream()
                .map(pinned -> linked(actor, pinned)).toList();
        return TmfResponses.page(queries.apply(all, QueryParameters.parse(query), PinnedAnswerRepresentations.ATTRIBUTES));
    }

    @Operation(summary = "Read a pinned answer", description = "Its state (FRESH, STALE, REFRESHING, FAILED), the "
            + "value of its last refresh, and why the last refresh failed, if it did. Supports fields. Only the "
            + "person who pinned it can read it.")
    @ApiResponse(responseCode = "200", description = "OK, with the fields asked for.",
            content = @Content(schema = @Schema(implementation = PinnedAnswerResource.class)))
    @GetMapping(path = "/pinnedAnswer/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<JsonNode> read(Actor actor, @PathVariable String id,
            @RequestParam MultiValueMap<String, String> query) {
        return ResponseEntity.ok().body(queries.select(linked(actor, pinnedAnswers.pinnedAnswer(actor, id)),
                QueryParameters.fieldsOnly(query), PinnedAnswerRepresentations.ATTRIBUTES));
    }

    @Operation(summary = "Refresh a pinned answer now", description = "No body. Reads the pinned gadget's data "
            + "source now and answers with the pinned answer as the refresh left it: FRESH, or FAILED with why. "
            + "Offered as arm:refresh while no refresh is running.")
    @PostMapping(path = "/pinnedAnswer/{id}/refresh", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PinnedAnswerResource> refresh(Actor actor, @PathVariable String id) {
        PinnedAnswer refreshed = refresher.refresh(pinnedAnswers.refreshable(actor, id), RefreshCause.ASKED)
                .orElseThrow(() -> new ResourceNotFoundException("pinned answer", id));
        return ResponseEntity.ok(linked(actor, refreshed));
    }

    private PinnedAnswerResource linked(Actor actor, PinnedAnswer pinned) {
        return PinnedAnswerRepresentations.resource(pinned, links.pinnedAnswer(actor, pinned));
    }
}
