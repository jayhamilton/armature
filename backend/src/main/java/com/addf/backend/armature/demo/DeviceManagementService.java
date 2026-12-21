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

/** The Device Management demo service: routers and access points with firmware and failover state (TMF639). */
@PrimaryAdapter
@RestController
@ConditionalOnBooleanProperty(name = "armature.demo.enabled", matchIfMissing = true)
@Tag(name = "Demo: Device Management", description = "Mock device management (TMF639 shaped)")
@RequestMapping(DemoData.DEVICES)
class DeviceManagementService {

    private final DemoScenario scenario;

    DeviceManagementService(DemoScenario scenario) {
        this.scenario = scenario;
    }

    @Operation(summary = "List devices")
    @GetMapping("/resource")
    List<Map<String, Object>> resources() {
        return DemoData.devices(scenario.step());
    }

    @Operation(summary = "Read a device")
    @GetMapping("/resource/{id}")
    Map<String, Object> resource(@PathVariable String id) {
        return DemoCollections.byId(resources(), id, "device");
    }
}
