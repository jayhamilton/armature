package com.addf.backend.armature.capability;

import java.util.LinkedHashMap;
import java.util.Map;

import com.addf.backend.armature.identity.Actor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Running a contributed command on a gadget (SPEC-INC-06, 06c): {@code POST /gadgetInstance/{id}/command/{command}},
 * the {@code arm:command} links a gadget's data offers. Translates HTTP into {@link CapabilityCommands} and
 * nothing else.
 */
@PrimaryAdapter
@RestController
@CrossOrigin
@Tag(name = "Commands", description = "Actions capabilities contribute to gadgets")
@ApiResponse(responseCode = "4XX", description = "A problem (RFC 9457)",
        content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE))
public class CommandController {

    private final CapabilityCommands commands;

    public CommandController(CapabilityCommands commands) {
        this.commands = commands;
    }

    @Operation(summary = "Run a contributed command on a gadget", description = "No body. Runs only while the "
            + "gadget's data offers it as arm:command: a live capability places it on the gadget's header, its when "
            + "clause holds for the gadget and its data now, and you may edit the board. Answers what the service did.")
    @PostMapping(path = "/gadgetInstance/{id}/command/{command}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> run(Actor actor, @PathVariable String id, @PathVariable String command) {
        CapabilityCommands.Result result = commands.run(actor, id, command);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("@type", "CommandResult");
        body.put("command", result.command());
        body.put("title", result.title());
        body.put("status", result.status());
        if (result.resource() != null) {
            body.put("resource", result.resource());
        }
        body.put("_links", Map.of("gadgetInstance", Map.of("href", "/gadgetInstance/" + id)));
        return ResponseEntity.ok(body);
    }
}
