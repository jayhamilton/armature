/**
 * The assistant: chat streamed as AG-UI events, and its four tools, which act on boards, read help, and answer with data as the signed in person (INC-03b, INC-05a). {@code agent.agui} is internal to this module.
 */
@ApplicationModule(displayName = "Agent", allowedDependencies = { "answer", "board", "datasource", "identity", "help", "problem", "tmf" })
package com.addf.backend.armature.agent;

import org.springframework.modulith.ApplicationModule;
