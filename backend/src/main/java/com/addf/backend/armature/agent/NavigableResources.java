package com.addf.backend.armature.agent;

import java.util.Map;
import java.util.Optional;

import com.addf.backend.armature.identity.Actor;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/**
 * Resources the assistant may read with {@code navigate_boards} beyond boards (SPEC-INC-20, 20a): a family of hrefs,
 * such as {@code /capability} and {@code /capability/{id}}, that the start of navigation links to. The agent module owns
 * this port and knows nothing of what it reads; the module that owns the resources implements it, and reads them as
 * that module's own API does for the same person.
 *
 * <p>Reading only. Nothing here changes anything: a change still goes through a proposal or a person.
 */
@SecondaryPort
public interface NavigableResources {

    /** What the start of navigation calls this family, such as {@code capabilities}. */
    String name();

    /** The href of its list, such as {@code /capability}. */
    String href();

    /** One sentence on what reading it tells, for the model. */
    String description();

    /**
     * What this family shows the person at the href, or empty when the href is not one of its own.
     *
     * @throws com.addf.backend.armature.problem.ProblemException as the API would answer, such as not found
     */
    Optional<Map<String, Object>> read(Actor actor, String href);
}
