package com.addf.backend.armature.answer;

import java.util.List;

import com.addf.backend.armature.answer.AnswerRepresentations.AnswerResource;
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
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * {@code /answer}: what the assistant answered with data (SPEC-INC-05, 05a). Translates HTTP into
 * {@link AnswerService} calls and nothing else. Answers are made by the assistant, so there is no
 * {@code POST} here.
 */
@PrimaryAdapter
@RestController
@CrossOrigin
@Tag(name = "Answers", description = "What the assistant answered with data, ready to pin")
@ApiResponse(responseCode = "4XX", description = "A problem (RFC 9457)",
        content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE))
@RequestMapping(path = "/answer", produces = MediaType.APPLICATION_JSON_VALUE)
public class AnswerController {

    private final AnswerService answers;
    private final PinnedAnswerLinks links;
    private final QueryEngine queries;

    public AnswerController(AnswerService answers, PinnedAnswerLinks links, QueryEngine queries) {
        this.answers = answers;
        this.links = links;
        this.queries = queries;
    }

    @Operation(summary = "List your answers", description = "Newest first. Supports fields, filtering, sort, "
            + "offset, and limit.")
    @GetMapping
    public ResponseEntity<List<JsonNode>> list(Actor actor, @RequestParam MultiValueMap<String, String> query) {
        List<AnswerResource> all = answers.answers(actor).stream().map(answer -> linked(actor, answer)).toList();
        return TmfResponses.page(queries.apply(all, QueryParameters.parse(query), AnswerRepresentations.ATTRIBUTES));
    }

    @Operation(summary = "Read an answer", description = "The question, the gadget that shows the answer, and "
            + "the data when it was answered. Supports fields. Only the person who asked can read it.")
    @GetMapping("/{id}")
    public ResponseEntity<JsonNode> read(Actor actor, @PathVariable String id,
            @RequestParam MultiValueMap<String, String> query) {
        return ResponseEntity.ok().body(queries.select(linked(actor, answers.answer(actor, id)),
                QueryParameters.fieldsOnly(query), AnswerRepresentations.ATTRIBUTES));
    }

    private AnswerResource linked(Actor actor, Answer answer) {
        return AnswerRepresentations.resource(answer, links.answer(actor, answer));
    }
}
