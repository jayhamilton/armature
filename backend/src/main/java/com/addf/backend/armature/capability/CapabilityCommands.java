package com.addf.backend.armature.capability;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.datasource.DataSourceUnavailableException;
import com.addf.backend.armature.datasource.GadgetDataLinks;
import com.addf.backend.armature.datasource.GadgetDataService;
import com.addf.backend.armature.datasource.EndpointClient;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Permission;
import com.addf.backend.armature.problem.NotPermittedException;
import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/**
 * Contributed commands on gadgets (SPEC-INC-06, 06c, decision 13). A gadget's data offers one {@code arm:command}
 * link per {@code gadget/header} menu item of a live capability whose {@code when} clause holds for the gadget and
 * its data, when the person may change the gadget's board ({@code board:edit}, decision 14): visibility and
 * permission in one place, on the server. Running a command checks the same three things, activates the
 * capability (the implicit {@code onCommand:} event), fills the request body's placeholders, and sends it to the
 * capability's endpoint through {@link EndpointClient}, with the same address allow list as a read.
 */
@Service
public class CapabilityCommands implements GadgetDataLinks {

    private final CapabilityRegistry registry;
    private final BoardService boards;
    private final GadgetDataService data;
    private final EndpointClient endpoints;

    public CapabilityCommands(CapabilityRegistry registry, BoardService boards, GadgetDataService data,
            EndpointClient endpoints) {
        this.registry = registry;
        this.boards = boards;
        this.data = data;
        this.endpoints = endpoints;
    }

    /** What a command did: the service's status, and the resource it made or changed, when it said so. */
    public record Result(String command, String title, int status, JsonNode resource) {
    }

    @Override
    public Map<String, Object> links(Actor actor, BoardService.PlacedGadget placed, JsonNode value) {
        if (!boards.permits(actor, Permission.BOARD_EDIT, placed.board())) {
            return Map.of();
        }
        List<Map<String, Object>> commands = new ArrayList<>();
        for (Offered offered : offered(placed, value)) {
            Map<String, Object> link = new LinkedHashMap<>();
            link.put("href", href(placed.gadget().id(), offered.command().command()));
            link.put("name", offered.command().command());
            link.put("title", offered.command().title());
            commands.add(link);
        }
        return commands.isEmpty() ? Map.of() : Map.of("arm:command", commands);
    }

    /** Runs a command on a gadget, as this actor, when the gadget offers it now. */
    public Result run(Actor actor, String gadgetId, String command) {
        BoardService.PlacedGadget placed = boards.gadgetInstance(actor, gadgetId);
        JsonNode value = data.read(actor, gadgetId).value();
        Offered offered = offered(placed, value).stream().filter(each -> each.command().command().equals(command))
                .findFirst().orElseThrow(() -> new ProblemException(ProblemType.COMMAND_NOT_OFFERED, "The gadget '"
                        + placed.gadget().title() + "' does not offer the command '" + command + "' now: no capability "
                        + "contributes it, or what the gadget shows does not call for it."));
        if (!boards.permits(actor, Permission.BOARD_EDIT, placed.board())) {
            throw NotPermittedException.missing(Permission.BOARD_EDIT.code(), "board", placed.board().id());
        }
        Capability capability = registry.activateIfInactive(offered.capability().id());
        if (!capability.contributes()) {
            throw new CapabilityUnavailableException(capability.id(), "could not be activated", true);
        }
        CapabilityManifest.Request request = offered.command().request();
        Map<String, Object> context = new LinkedHashMap<>(GadgetContext.of(placed, value));
        CapabilitySettings.effective(capability).forEach((key, setting) -> context.put("config." + key, setting));
        JsonNode body = CommandTemplate.fill(request.body(), context);
        EndpointClient.Answer answer;
        try {
            answer = endpoints.send(request.endpoint(), request.method(), request.path(), body);
        } catch (DataSourceUnavailableException unreachable) {
            throw new ProblemException(ProblemType.COMMAND_FAILED, "The command '" + offered.command().title()
                    + "' was not carried out: " + unreachable.detail());
        }
        if (!answer.ok()) {
            String said = answer.body() != null && answer.body().has("detail") ? " It said: " + answer.body().get("detail").asString() : "";
            throw new ProblemException(ProblemType.COMMAND_FAILED, "The service refused the command '"
                    + offered.command().title() + "' with status " + answer.status() + "." + said);
        }
        return new Result(command, offered.command().title(), answer.status(), answer.body());
    }

    public static String href(String gadgetId, String command) {
        return "/gadgetInstance/" + gadgetId + "/command/" + command;
    }

    private record Offered(Capability capability, CapabilityManifest.Command command) {
    }

    /** The commands live capabilities place on this gadget's header whose clause holds now. */
    private List<Offered> offered(BoardService.PlacedGadget placed, JsonNode value) {
        Map<String, Object> context = GadgetContext.of(placed, value);
        List<Offered> offered = new ArrayList<>();
        for (Capability capability : registry.capabilities()) {
            if (!capability.contributes()) {
                continue;
            }
            CapabilityManifest.Contributes contributes = capability.manifest().contributes();
            for (CapabilityManifest.MenuItem item : contributes.menus().getOrDefault("gadget/header", List.of())) {
                Optional<CapabilityManifest.Command> command = contributes.commands().stream()
                        .filter(each -> each.command().equals(item.command())).findFirst();
                if (command.isPresent() && (item.when() == null || WhenClause.parse(item.when()).holds(context))) {
                    offered.add(new Offered(capability, command.get()));
                }
            }
        }
        return offered;
    }
}
