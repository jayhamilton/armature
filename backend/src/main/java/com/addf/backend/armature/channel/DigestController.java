package com.addf.backend.armature.channel;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.board.BoardLinks;
import com.addf.backend.armature.identity.Actor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** {@code /digest}: boards sent to their owner on a schedule (SPEC-INC-09, 09d). Only one's own. */
@PrimaryAdapter
@RestController
@Tag(name = "Notifications", description = "Your channels, and what Armature sent you on them")
@ApiResponse(responseCode = "4XX", description = "A problem (RFC 9457)",
        content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE))
class DigestController {

    private final DigestService digests;

    DigestController(DigestService digests) {
        this.digests = digests;
    }

    @Operation(summary = "Make a digest of a board", description = "board: a board you may read; schedule: { every: week "
            + "| day, day: MONDAY (weekly), time: 08:00, zone: America/New_York }; channels: the channels to send it on, at "
            + "your addresses for them, or none for your preference's chain.")
    @PostMapping(path = "/digest", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Map<String, Object>> create(Actor actor, @RequestBody DigestService.DigestRequest request) {
        Digest made = digests.create(actor, request);
        return ResponseEntity.created(URI.create(href(made.id()))).body(representation(made));
    }

    @Operation(summary = "List your digests")
    @GetMapping(path = "/digest", produces = MediaType.APPLICATION_JSON_VALUE)
    List<Map<String, Object>> list(Actor actor) {
        return digests.digests(actor).stream().map(DigestController::representation).toList();
    }

    @Operation(summary = "Read one of your digests")
    @GetMapping(path = "/digest/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    Map<String, Object> read(Actor actor, @PathVariable String id) {
        return representation(digests.digest(actor, id));
    }

    @Operation(summary = "Send a digest now", description = "Builds it as you and sends it as its schedule would; the "
            + "next run moves on from now. The answer shows lastRun and its notification.")
    @PostMapping(path = "/digest/{id}/send", produces = MediaType.APPLICATION_JSON_VALUE)
    Map<String, Object> send(Actor actor, @PathVariable String id) {
        return representation(digests.sendNow(actor, id));
    }

    @Operation(summary = "Remove a digest")
    @DeleteMapping(path = "/digest/{id}")
    ResponseEntity<Void> delete(Actor actor, @PathVariable String id) {
        digests.delete(actor, id);
        return ResponseEntity.noContent().build();
    }

    static String href(String id) {
        return "/digest/" + id;
    }

    private static Map<String, Object> representation(Digest digest) {
        Map<String, Object> shown = new LinkedHashMap<>();
        shown.put("id", digest.id());
        shown.put("href", href(digest.id()));
        shown.put("@type", "Digest");
        shown.put("board", Map.of("id", digest.boardId(), "href", "/board/" + digest.boardId()));
        Map<String, Object> schedule = new LinkedHashMap<>();
        schedule.put("every", digest.schedule().every());
        if (digest.schedule().day() != null) {
            schedule.put("day", digest.schedule().day().name());
        }
        schedule.put("time", digest.schedule().time().toString());
        schedule.put("zone", digest.schedule().zone().getId());
        shown.put("schedule", schedule);
        shown.put("channels", digest.channels());
        shown.put("nextRun", digest.nextRun().toString());
        if (digest.lastRun() != null) {
            Map<String, Object> run = new LinkedHashMap<>();
            run.put("at", digest.lastRun().at().toString());
            run.put("outcome", digest.lastRun().outcome());
            if (digest.lastRun().notification() != null) {
                run.put("notification", Map.of("href", "/notification/" + digest.lastRun().notification()));
            }
            shown.put("lastRun", run);
        }
        Map<String, Object> links = new LinkedHashMap<>();
        links.put("self", Map.of("href", href(digest.id())));
        links.put("curies", List.of(BoardLinks.CURIE));
        links.put("arm:board", Map.of("href", "/board/" + digest.boardId()));
        links.put("arm:send", Map.of("href", href(digest.id()) + "/send", "title", "Send this digest now"));
        shown.put("_links", links);
        return shown;
    }
}
