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

/** The Traffic demo service: the online store and its visitors by day. */
@PrimaryAdapter
@RestController
@ConditionalOnBooleanProperty(name = "armature.demo.enabled", matchIfMissing = true)
@Tag(name = "Demo: Traffic", description = "Mock website traffic service")
@RequestMapping(DemoData.TRAFFIC)
class TrafficService {

    private final DemoScenario scenario;

    TrafficService(DemoScenario scenario) {
        this.scenario = scenario;
    }

    @Operation(summary = "List sites with their usual traffic")
    @GetMapping("/site")
    List<Map<String, Object>> sites() {
        return DemoData.trafficSites(scenario.step());
    }

    @Operation(summary = "Read a site")
    @GetMapping("/site/{id}")
    Map<String, Object> site(@PathVariable String id) {
        return DemoCollections.byId(sites(), id, "site");
    }

    @Operation(summary = "List visitors by day")
    @GetMapping("/day")
    List<Map<String, Object>> days() {
        return DemoData.visitors(scenario.step());
    }

    @Operation(summary = "Read one day's visitors")
    @GetMapping("/day/{id}")
    Map<String, Object> day(@PathVariable String id) {
        return DemoCollections.byId(days(), id, "day");
    }
}
