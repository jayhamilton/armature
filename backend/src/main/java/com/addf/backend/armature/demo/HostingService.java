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
 * The Hosting demo service: the online store's site and its health, its incidents, and the support ticket command.
 */
@PrimaryAdapter
@RestController
@ConditionalOnBooleanProperty(name = "armature.demo.enabled", matchIfMissing = true)
@Tag(name = "Demo: Hosting", description = "Mock hosting service")
@RequestMapping(DemoData.HOSTING)
class HostingService {

    private final DemoScenario scenario;
    private final List<Map<String, Object>> tickets = new CopyOnWriteArrayList<>();

    HostingService(DemoScenario scenario) {
        this.scenario = scenario;
    }

    @Operation(summary = "List sites with their health")
    @GetMapping("/site")
    List<Map<String, Object>> sites() {
        return DemoData.sites(scenario.step());
    }

    @Operation(summary = "Read a site")
    @GetMapping("/site/{id}")
    Map<String, Object> site(@PathVariable String id) {
        return DemoCollections.byId(sites(), id, "site");
    }

    @Operation(summary = "List incidents")
    @GetMapping("/incident")
    List<Map<String, Object>> incidents() {
        return DemoData.incidents(scenario.step());
    }

    @Operation(summary = "Read an incident")
    @GetMapping("/incident/{id}")
    Map<String, Object> incident(@PathVariable String id) {
        return DemoCollections.byId(incidents(), id, "incident");
    }

    @Operation(summary = "List support tickets")
    @GetMapping("/ticket")
    List<Map<String, Object>> tickets() {
        return new ArrayList<>(tickets);
    }

    @Operation(summary = "Open a support ticket", description = "Needs a description; severity defaults to major.")
    @PostMapping("/ticket")
    ResponseEntity<Map<String, Object>> openTicket(@RequestBody Map<String, Object> request) {
        Object description = request.get("description");
        if (!(description instanceof String text) || text.isBlank()) {
            throw new InvalidRequestException(List.of(new FieldProblem("/description", "say what is wrong.")));
        }
        String id = "tt-" + (1001 + tickets.size());
        Map<String, Object> ticket = new LinkedHashMap<>();
        ticket.put("id", id);
        ticket.put("href", DemoData.HOSTING + "/ticket/" + id);
        ticket.put("@type", "Ticket");
        ticket.put("description", text);
        ticket.put("severity", request.getOrDefault("severity", "major"));
        ticket.put("status", "acknowledged");
        tickets.add(ticket);
        return ResponseEntity.created(URI.create((String) ticket.get("href"))).body(ticket);
    }

    @Operation(summary = "Read a support ticket")
    @GetMapping("/ticket/{id}")
    Map<String, Object> ticket(@PathVariable String id) {
        return DemoCollections.byId(tickets(), id, "support ticket");
    }
}
