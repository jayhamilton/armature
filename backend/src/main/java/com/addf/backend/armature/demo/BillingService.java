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

/** The Billing demo service: this month's bill and its charges by service (TMF678). */
@PrimaryAdapter
@RestController
@ConditionalOnBooleanProperty(name = "armature.demo.enabled", matchIfMissing = true)
@Tag(name = "Demo: Billing", description = "Mock billing (TMF678 shaped)")
@RequestMapping(DemoData.BILLING)
class BillingService {

    private final DemoScenario scenario;

    BillingService(DemoScenario scenario) {
        this.scenario = scenario;
    }

    @Operation(summary = "List bills")
    @GetMapping("/customerBill")
    List<Map<String, Object>> bills() {
        return DemoData.bills(scenario.step());
    }

    @Operation(summary = "Read a bill")
    @GetMapping("/customerBill/{id}")
    Map<String, Object> bill(@PathVariable String id) {
        return DemoCollections.byId(bills(), id, "bill");
    }

    @Operation(summary = "List the bill's charges by service")
    @GetMapping("/appliedCustomerBillingRate")
    List<Map<String, Object>> charges() {
        return DemoData.charges(scenario.step());
    }

    @Operation(summary = "Read a charge")
    @GetMapping("/appliedCustomerBillingRate/{id}")
    Map<String, Object> charge(@PathVariable String id) {
        return DemoCollections.byId(charges(), id, "charge");
    }
}
