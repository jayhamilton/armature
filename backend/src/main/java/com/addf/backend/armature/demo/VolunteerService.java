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

/**
 * The Volunteers demo service (SPEC-INC-19): a community food drive, its shifts, and the drivers who could fill the last
 * places. It has nothing to do with the online store, so {@link DemoScenario} does not move it.
 */
@PrimaryAdapter
@RestController
@ConditionalOnBooleanProperty(name = "armature.demo.enabled", matchIfMissing = true)
@Tag(name = "Demo: Volunteers", description = "Mock volunteer sign up service")
@RequestMapping(VolunteerData.VOLUNTEERS)
class VolunteerService {

    @Operation(summary = "List food drives with their places filled")
    @GetMapping("/drive")
    List<Map<String, Object>> drives() {
        return VolunteerData.drives();
    }

    @Operation(summary = "Read a food drive")
    @GetMapping("/drive/{id}")
    Map<String, Object> drive(@PathVariable String id) {
        return DemoCollections.byId(drives(), id, "food drive");
    }

    @Operation(summary = "List the food drive's shifts")
    @GetMapping("/shift")
    List<Map<String, Object>> shifts() {
        return VolunteerData.shifts();
    }

    @Operation(summary = "Read a shift")
    @GetMapping("/shift/{id}")
    Map<String, Object> shift(@PathVariable String id) {
        return DemoCollections.byId(shifts(), id, "shift");
    }

    @Operation(summary = "List drivers who are free for a shift that needs drivers")
    @GetMapping("/driver")
    List<Map<String, Object>> drivers() {
        return VolunteerData.drivers();
    }

    @Operation(summary = "Read a driver")
    @GetMapping("/driver/{id}")
    Map<String, Object> driver(@PathVariable String id) {
        return DemoCollections.byId(drivers(), id, "driver");
    }
}
