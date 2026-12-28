package com.addf.backend.armature.demo;

import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The Servers demo service: the store's servers and which of them automatic scaling added. */
@PrimaryAdapter
@RestController
@ConditionalOnBooleanProperty(name = "armature.demo.enabled", matchIfMissing = true)
@Tag(name = "Demo: Servers", description = "Mock server management")
@RequestMapping(DemoData.SERVERS)
class ServerService {

    private final DemoScenario scenario;

    ServerService(DemoScenario scenario) {
        this.scenario = scenario;
    }

    @Operation(summary = "List servers")
    @GetMapping("/server")
    List<Map<String, Object>> servers() {
        return DemoData.servers(scenario.step());
    }

    @Operation(summary = "Read a server")
    @GetMapping("/server/{id}")
    Map<String, Object> server(@PathVariable String id) {
        return DemoCollections.byId(servers(), id, "server");
    }
}
