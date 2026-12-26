/**
 * Armature's own hub (SPEC-INC-09, 09b): the TMF 630 {@code /hub} subscription resource, so another system is told
 * what happened in Armature by webhook instead of polling. A subscriber names its callback and the event types it
 * wants; deliveries are CloudEvents in structured JSON, signed the Standard Webhooks way with the subscription's
 * secret, and only of events the subscriber may see, decided per event type ({@link
 * com.addf.backend.armature.hub.HubAudience}) when the event is delivered. {@code hub.internal} holds the storage
 * adapters.
 */
@ApplicationModule(displayName = "Hub", allowedDependencies = { "answer", "board", "capability", "datasource",
        "identity", "patterns", "problem", "tmf" })
package com.addf.backend.armature.hub;

import org.springframework.modulith.ApplicationModule;
