/**
 * The assistant: chat streamed as AG-UI events, and its three tools, which act on boards and read help as the signed in person (INC-03b). {@code agent.agui} is internal to this module.
 */
@ApplicationModule(displayName = "Agent", allowedDependencies = { "board", "identity", "help", "problem" })
package com.addf.backend.armature.agent;

import org.springframework.modulith.ApplicationModule;
