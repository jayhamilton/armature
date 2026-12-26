package com.addf.backend.armature.hub;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.identity.Actor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /hub}: subscriptions to Armature's events, TMF 630's way (SPEC-INC-09, 09b). {@code POST} answers 201 with
 * the subscription and its {@code secret}, the only time the secret is shown; {@code GET} lists the caller's own.
 */
@PrimaryAdapter
@RestController
@Tag(name = "Hub", description = "Subscriptions to Armature's events, delivered by webhook")
@ApiResponse(responseCode = "4XX", description = "A problem (RFC 9457)",
        content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE))
class HubController {

    /** What a subscription request may hold. */
    record SubscriptionRequest(String callback, String query) {
    }

    private final HubService hub;

    HubController(HubService hub) {
        this.hub = hub;
    }

    @Operation(summary = "Subscribe to Armature's events", description = "callback: where to deliver (a host on "
            + "armature.datasource.allowed-hosts); query: eventType=<type>,<type>, or none for every type. Deliveries are "
            + "CloudEvents in structured JSON, signed the Standard Webhooks way with the secret in this answer, which is "
            + "not shown again. Only events about what you may read are delivered.")
    @PostMapping(path = "/hub", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Map<String, Object>> subscribe(Actor actor, @RequestBody SubscriptionRequest request) {
        HubSubscription made = hub.subscribe(actor, request.callback(), request.query());
        Map<String, Object> body = representation(made);
        body.put("secret", made.secret());
        return ResponseEntity.created(URI.create(href(made.id()))).body(body);
    }

    @Operation(summary = "List your subscriptions", description = "Each with how its last delivery went.")
    @GetMapping(path = "/hub", produces = MediaType.APPLICATION_JSON_VALUE)
    List<Map<String, Object>> list(Actor actor) {
        return hub.subscriptions(actor).stream().map(HubController::representation).toList();
    }

    @Operation(summary = "Read one of your subscriptions")
    @GetMapping(path = "/hub/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    Map<String, Object> read(Actor actor, @PathVariable String id) {
        return representation(hub.subscription(actor, id));
    }

    @Operation(summary = "Unsubscribe", description = "Deliveries stop at once.")
    @DeleteMapping(path = "/hub/{id}")
    ResponseEntity<Void> unsubscribe(Actor actor, @PathVariable String id) {
        hub.unsubscribe(actor, id);
        return ResponseEntity.noContent().build();
    }

    static String href(String id) {
        return "/hub/" + id;
    }

    private static Map<String, Object> representation(HubSubscription subscription) {
        Map<String, Object> shown = new LinkedHashMap<>();
        shown.put("id", subscription.id());
        shown.put("href", href(subscription.id()));
        shown.put("@type", "Hub");
        shown.put("callback", subscription.callback());
        shown.put("query", subscription.query());
        shown.put("creationDate", subscription.creationDate().toString());
        if (subscription.lastDelivery() != null) {
            HubSubscription.Delivery last = subscription.lastDelivery();
            Map<String, Object> delivery = new LinkedHashMap<>();
            delivery.put("event", last.event());
            delivery.put("type", last.type());
            delivery.put("at", last.at().toString());
            delivery.put("status", last.status());
            delivery.put("attempts", last.attempts());
            delivery.put("succeeded", last.succeeded());
            shown.put("lastDelivery", delivery);
        }
        shown.put("_links", Map.of("self", Map.of("href", href(subscription.id()))));
        return shown;
    }
}
