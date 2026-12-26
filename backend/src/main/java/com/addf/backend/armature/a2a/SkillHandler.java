package com.addf.backend.armature.a2a;

import java.util.Map;

import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import io.a2a.spec.AgentSkill;

/**
 * One goal level skill Armature offers peer agents: how the agent card describes it, and how a request for it
 * becomes artifacts.
 *
 * <h2>Pattern</h2>
 * Strategy with registry: {@link ArmatureAgentExecutor} looks the handler up by the skill id the request names, and
 * the agent card lists every registered handler's {@link #skill()}.
 *
 * <h2>Principle</h2>
 * Open/Closed: a new skill is a new {@code @Component} implementing this interface; neither the executor nor the
 * card changes.
 *
 * <h2>Why here</h2>
 * The plan names three skills and the agent card is generated from them, so the card can never offer a skill the
 * executor does not have.
 *
 * <h2>How to extend</h2>
 * Implement {@link #skill()} with an id, a description, and an example input, and {@link #handle} by calling the
 * same services the assistant uses, as the actor. Throw the services' problems; the executor fails the task with
 * them.
 *
 * <h2>See also</h2>
 * {@code docs/patterns/strategy-registry.md}, SPEC-INC-08.
 */
@DesignPattern(pattern = Pattern.STRATEGY_REGISTRY, role = "Strategy", doc = "docs/patterns/strategy-registry.md")
@SolidPrinciple(value = Principle.OPEN_CLOSED, note = "A new skill is a new handler; the executor and card do not change.")
public interface SkillHandler {

    /** How the agent card describes the skill; its {@code id} is what a request names. */
    AgentSkill skill();

    /**
     * Carries out one request for the skill, as {@code actor}.
     *
     * @param input the request's data part, without {@code skill}
     */
    SkillResult handle(Actor actor, Map<String, Object> input);
}
