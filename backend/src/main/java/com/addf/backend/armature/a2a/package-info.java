/**
 * Armature as an A2A agent (SPEC-INC-08): its agent card, a JSON-RPC endpoint for peer agents, and the executor
 * that turns a peer's request for a goal level skill ({@code compose-board}, {@code answer-with-gadget},
 * {@code summarize-board}) into a task whose artifacts the peer can use. Built on the A2A project's Java SDK
 * (decision 2); the SDK's types stay in this module.
 */
@ApplicationModule(displayName = "A2A agent", allowedDependencies = { "agent", "answer", "board", "datasource",
        "identity", "patterns", "problem" })
package com.addf.backend.armature.a2a;

import org.springframework.modulith.ApplicationModule;
