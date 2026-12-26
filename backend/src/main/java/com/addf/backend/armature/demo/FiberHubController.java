package com.addf.backend.armature.demo;

import java.net.URI;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import com.addf.backend.armature.problem.ResourceNotFoundException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /demo/fiber/hub}: the Fiber demo service's TMF 630 event subscriptions (SPEC-INC-09, 09a). {@code secret}
 * is the extension Armature adds to a TMF hub subscription, so the hub can sign what it sends.
 */
@PrimaryAdapter
@RestController
@ConditionalOnBooleanProperty(name = "armature.demo.enabled", matchIfMissing = true)
@Tag(name = "Demo: Fiber", description = "Mock fiber service (TMF638, TMF642, TMF621 shaped)")
@RequestMapping(DemoData.FIBER + "/hub")
class FiberHubController {

    private final FiberHub hub;

    FiberHubController(FiberHub hub) {
        this.hub = hub;
    }

    @Operation(summary = "Subscribe to fiber events", description = "callback (this Armature's own /listener/ path), "
            + "query eventType=connection.degraded,connection.restored,connection.changed, and an optional signing "
            + "secret (Standard Webhooks).")
    @PostMapping
    ResponseEntity<Map<String, Object>> subscribe(@RequestBody Map<String, Object> request) {
        Object callback = request.get("callback");
        if (!(callback instanceof String address) || address.isBlank()) {
            throw new InvalidRequestException(List.of(new FieldProblem("/callback", "is required.")));
        }
        Object query = request.get("query");
        Object secret = request.get("secret");
        FiberHub.Subscriber made;
        try {
            made = hub.subscribe(address, query instanceof String text ? text : null,
                    secret instanceof String text ? text : null);
        } catch (IllegalArgumentException refused) {
            throw new InvalidRequestException(List.of(new FieldProblem("/callback", refused.getMessage())));
        }
        return ResponseEntity.created(URI.create(DemoData.FIBER + "/hub/" + made.id())).body(made.representation());
    }

    @Operation(summary = "List the fiber hub's subscriptions")
    @GetMapping
    List<Map<String, Object>> list() {
        return hub.subscribers().stream().map(FiberHub.Subscriber::representation).toList();
    }

    @Operation(summary = "Read a subscription")
    @GetMapping("/{id}")
    Map<String, Object> read(@PathVariable String id) {
        return hub.subscriber(id).map(FiberHub.Subscriber::representation)
                .orElseThrow(() -> new ResourceNotFoundException("subscription", id));
    }

    @Operation(summary = "Unsubscribe")
    @DeleteMapping("/{id}")
    ResponseEntity<Void> unsubscribe(@PathVariable String id) {
        if (!hub.unsubscribe(id)) {
            throw new ResourceNotFoundException("subscription", id);
        }
        return ResponseEntity.noContent().build();
    }
}
