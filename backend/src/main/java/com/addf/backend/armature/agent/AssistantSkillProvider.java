package com.addf.backend.armature.agent;

import java.util.List;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

/**
 * Skills the assistant may follow (SPEC-INC-13, 13c). The agent module owns this port and knows nothing of
 * capabilities; the capability module implements it for the capabilities trusted to contribute them.
 */
@SecondaryPort
public interface AssistantSkillProvider {

    /** The skills on offer now. */
    List<AssistantSkill> skills();
}
