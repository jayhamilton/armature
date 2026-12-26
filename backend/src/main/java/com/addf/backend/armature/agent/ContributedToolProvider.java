package com.addf.backend.armature.agent;

import java.util.List;

import com.addf.backend.armature.identity.Actor;
import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.springframework.ai.tool.ToolCallback;

/**
 * Tools the assistant may use in a turn beyond its own (SPEC-INC-07, 07b): a capability's MCP tools, named with
 * their prefix and filtered by its manifest. The agent module owns this port and knows nothing of capabilities or
 * MCP; the capability module implements it.
 */
@SecondaryPort
public interface ContributedToolProvider {

    /** The tools offered to this signed in person now; none for nobody signed in. */
    List<ToolCallback> tools(Actor actor);
}
