/**
 * Armature as an MCP client (SPEC-INC-07, 07a; the plan's Phase 4): connections to MCP servers over streamable
 * HTTP, reached only through the same address allow list as REST endpoints. It answers in its own records, so no
 * other module sees the MCP SDK's types, and it knows nothing of capabilities: the capability module tells it
 * which address to talk to.
 */
@ApplicationModule(displayName = "MCP client", allowedDependencies = { "datasource", "patterns", "problem" })
package com.addf.backend.armature.mcpclient;

import org.springframework.modulith.ApplicationModule;
