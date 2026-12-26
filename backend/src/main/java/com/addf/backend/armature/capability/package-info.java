/**
 * Capabilities: services described by a manifest modeled on the VS Code extension manifest (ADR-0012,
 * SPEC-INC-06). The registry validates manifests, keeps each capability's lifecycle ({@code DISCOVERED} to
 * {@code ACTIVE}, {@code FAILED}, {@code DISABLED}), and serves {@code /capability}. What a capability
 * contributes reaches the other modules through ports those modules own (INC-06b), so nothing depends on
 * this module. Since SPEC-INC-07 a capability can be an MCP server, read through the {@code mcpclient} module, and
 * since SPEC-INC-09 its service can send events, which Armature subscribes to at the service's hub and receives at
 * {@code /listener/capability/{id}}.
 * {@code capability.internal} holds the storage adapters.
 */
@ApplicationModule(displayName = "Capability", allowedDependencies = { "a2aclient", "agent", "answer", "board", "datasource", "help",
        "identity", "lifecycle", "mcpclient", "patterns", "problem", "stream", "tmf" })
package com.addf.backend.armature.capability;

import org.springframework.modulith.ApplicationModule;
