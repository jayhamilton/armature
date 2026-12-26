package com.addf.backend.armature.capability;

import com.addf.backend.armature.datasource.WebhookSignature;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code POST /listener/capability/{id}}: where a capability's service delivers the events Armature subscribed to
 * at its hub (SPEC-INC-09, 09a). An open path (decision 4): a service has no Armature token, so the Standard
 * Webhooks signature, with the secret Armature gave the hub, is its proof. {@link CapabilityEvents} decides.
 */
@PrimaryAdapter
@RestController
@Tag(name = "Capabilities", description = "Services described by a manifest, and what they contribute")
@ApiResponse(responseCode = "4XX", description = "A problem (RFC 9457)",
        content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE))
class CapabilityListenerController {

    private final CapabilityEvents events;

    CapabilityListenerController(CapabilityEvents events) {
        this.events = events;
    }

    @Operation(summary = "Receive an event from a capability's service", description = "A TMF event (eventId, "
            + "eventTime, eventType, event) that the capability's manifest declares, signed the Standard Webhooks way "
            + "(webhook-id, webhook-timestamp, webhook-signature) with the secret Armature sent when it subscribed at "
            + "the service's hub. 204 when accepted, also for a repeated eventId; 401 webhook-signature-invalid when "
            + "the signature does not check out; 400 invalid-request when the type is not declared or the event does "
            + "not fit its schema.")
    @PostMapping(path = CapabilityWebhooks.LISTENER + "{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Void> receive(@PathVariable String id,
            @RequestHeader(name = WebhookSignature.ID, required = false) String messageId,
            @RequestHeader(name = WebhookSignature.TIMESTAMP, required = false) String timestamp,
            @RequestHeader(name = WebhookSignature.SIGNATURE, required = false) String signature,
            @RequestBody String body) {
        events.receive(id, messageId, timestamp, signature, body);
        return ResponseEntity.noContent().build();
    }
}
