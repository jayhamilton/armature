package com.addf.backend.armature.demo;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The Fiber demo service: connection health (TMF638 {@code Service}), the outage (TMF642 {@code Alarm}),
 * and the repair ticket command (TMF621 {@code TroubleTicket}).
 */
@PrimaryAdapter
@RestController
@ConditionalOnBooleanProperty(name = "armature.demo.enabled", matchIfMissing = true)
@Tag(name = "Demo: Fiber", description = "Mock fiber service (TMF638, TMF642, TMF621 shaped)")
@RequestMapping(DemoData.FIBER)
class FiberService {

    private final DemoScenario scenario;
    private final List<Map<String, Object>> tickets = new CopyOnWriteArrayList<>();

    FiberService(DemoScenario scenario) {
        this.scenario = scenario;
    }

    @Operation(summary = "List fiber services with their connection health")
    @GetMapping("/service")
    List<Map<String, Object>> services() {
        return DemoData.fiberServices(scenario.step());
    }

    @Operation(summary = "Read a fiber service")
    @GetMapping("/service/{id}")
    Map<String, Object> service(@PathVariable String id) {
        return DemoCollections.byId(services(), id, "fiber service");
    }

    @Operation(summary = "List alarms on the fiber network")
    @GetMapping("/alarm")
    List<Map<String, Object>> alarms() {
        return DemoData.fiberAlarms(scenario.step());
    }

    @Operation(summary = "Read an alarm")
    @GetMapping("/alarm/{id}")
    Map<String, Object> alarm(@PathVariable String id) {
        return DemoCollections.byId(alarms(), id, "alarm");
    }

    @Operation(summary = "List repair tickets")
    @GetMapping("/troubleTicket")
    List<Map<String, Object>> tickets() {
        return new ArrayList<>(tickets);
    }

    @Operation(summary = "Open a repair ticket", description = "Needs a description; severity defaults to major.")
    @PostMapping("/troubleTicket")
    ResponseEntity<Map<String, Object>> openTicket(@RequestBody Map<String, Object> request) {
        Object description = request.get("description");
        if (!(description instanceof String text) || text.isBlank()) {
            throw new InvalidRequestException(List.of(new FieldProblem("/description", "say what is wrong.")));
        }
        String id = "tt-" + (1001 + tickets.size());
        Map<String, Object> ticket = new LinkedHashMap<>();
        ticket.put("id", id);
        ticket.put("href", DemoData.FIBER + "/troubleTicket/" + id);
        ticket.put("@type", "TroubleTicket");
        ticket.put("description", text);
        ticket.put("severity", request.getOrDefault("severity", "major"));
        ticket.put("status", "acknowledged");
        tickets.add(ticket);
        return ResponseEntity.created(URI.create((String) ticket.get("href"))).body(ticket);
    }

    @Operation(summary = "Read a repair ticket")
    @GetMapping("/troubleTicket/{id}")
    Map<String, Object> ticket(@PathVariable String id) {
        return DemoCollections.byId(tickets(), id, "trouble ticket");
    }
}
