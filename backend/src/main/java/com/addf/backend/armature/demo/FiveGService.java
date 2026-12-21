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

/** The 5G demo service: the failover line (TMF638 {@code Service}) and daily data usage (TMF635 {@code Usage}). */
@PrimaryAdapter
@RestController
@ConditionalOnBooleanProperty(name = "armature.demo.enabled", matchIfMissing = true)
@Tag(name = "Demo: 5G", description = "Mock 5G service (TMF638, TMF635 shaped)")
@RequestMapping(DemoData.FIVE_G)
class FiveGService {

    private final DemoScenario scenario;

    FiveGService(DemoScenario scenario) {
        this.scenario = scenario;
    }

    @Operation(summary = "List 5G lines")
    @GetMapping("/service")
    List<Map<String, Object>> services() {
        return DemoData.fiveGServices(scenario.step());
    }

    @Operation(summary = "Read a 5G line")
    @GetMapping("/service/{id}")
    Map<String, Object> service(@PathVariable String id) {
        return DemoCollections.byId(services(), id, "5G line");
    }

    @Operation(summary = "List daily data usage")
    @GetMapping("/usage")
    List<Map<String, Object>> usage() {
        return DemoData.fiveGUsage(scenario.step());
    }

    @Operation(summary = "Read one day's usage")
    @GetMapping("/usage/{id}")
    Map<String, Object> usage(@PathVariable String id) {
        return DemoCollections.byId(usage(), id, "usage record");
    }
}
