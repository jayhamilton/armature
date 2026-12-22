/**
 * MCP Apps: MCP tools paired with {@code ui://} resources that MCP hosts render inline. {@code present_chart}
 * pins a chart meant for the dashboard as an answer (INC-05d).
 */
@ApplicationModule(displayName = "MCP Apps", allowedDependencies = { "agent", "answer", "board", "identity", "problem" })
package com.addf.backend.armature.mcpapp;

import org.springframework.modulith.ApplicationModule;
