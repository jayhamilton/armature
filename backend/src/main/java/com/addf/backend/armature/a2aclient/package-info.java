/**
 * Armature as an A2A client (SPEC-INC-08, 08d): reading a peer agent's card and asking it for a skill, over JSON-RPC,
 * reached only through the same address allow list as REST endpoints and MCP servers. It answers in its own records,
 * so no other module sees the A2A SDK's types, and it knows nothing of capabilities: the capability module tells it
 * which card to read.
 */
@ApplicationModule(displayName = "A2A client", allowedDependencies = { "datasource", "patterns", "problem" })
package com.addf.backend.armature.a2aclient;

import org.springframework.modulith.ApplicationModule;
