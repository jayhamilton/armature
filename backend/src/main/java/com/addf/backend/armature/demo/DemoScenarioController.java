package com.addf.backend.armature.demo;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code /demo/scenario}: read the demo scenario's step, or move it to show live data changing. */
@PrimaryAdapter
@RestController
@ConditionalOnBooleanProperty(name = "armature.demo.enabled", matchIfMissing = true)
@Tag(name = "Demo: scenario", description = "Moves the four demo services through the slowdown scenario")
@RequestMapping("/demo/scenario")
class DemoScenarioController {

    private final DemoScenario scenario;

    DemoScenarioController(DemoScenario scenario) {
        this.scenario = scenario;
    }

    @Operation(summary = "Read the scenario's step")
    @GetMapping
    Map<String, Object> read() {
        return representation();
    }

    @Operation(summary = "Move the scenario", description = "normal, slowdown, recovered, billed, or credited.")
    @PostMapping("/{step}")
    Map<String, Object> move(@PathVariable String step) {
        scenario.move(DemoStep.fromValue(step).orElseThrow(() -> new InvalidRequestException(List.of(
                new FieldProblem("/step", "use one of " + steps() + ".")))));
        return representation();
    }

    private Map<String, Object> representation() {
        return Map.of("@type", "DemoScenario", "step", scenario.step().value(), "steps", steps());
    }

    private static List<String> steps() {
        return Arrays.stream(DemoStep.values()).map(DemoStep::value).toList();
    }
}
