/**
 * The event stream (INC-04c, ADR-0009): {@code GET /eventStream?board={id}}, one Server Sent Events
 * stream per client and board, carrying thin events with links ({@code gadget.data.changed},
 * {@code board.lifecycle}). A client that reconnects with {@code Last-Event-ID} gets what it missed from
 * the {@link com.addf.backend.armature.stream.EventLog}, or {@code reset} when that is too far back.
 */
@ApplicationModule(displayName = "Event stream", allowedDependencies = { "board", "datasource", "identity", "problem" })
package com.addf.backend.armature.stream;

import org.springframework.modulith.ApplicationModule;
