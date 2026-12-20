package com.addf.backend.armature.identity;

import java.util.Optional;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/**
 * Finds a resource of one {@code @type} by id and says whose it is. Method security
 * ({@code hasPermission(#id, 'Board', 'board:edit')}) knows only an id and a type; an
 * implementation of this interface turns them into a {@link ProtectedResource}.
 *
 * <h2>Pattern</h2>
 * Adapter: identity asks the question in its own terms, and the module that owns the resource
 * answers it from its own repository.
 *
 * <h2>Principle</h2>
 * Dependency inversion: identity owns this interface and the board module implements it, so the
 * module dependency keeps pointing from board to identity even though identity needs to know about
 * boards. Without it, identity would have to depend on board, and the two would form a cycle.
 *
 * <h2>Why here</h2>
 * {@code AccessPolicy} decides from the resource's organization, owner, and state, which only the
 * owning module can supply.
 *
 * <h2>How to extend</h2>
 * A new protected resource type is a new {@code @Component} implementing this interface in the
 * module that owns the resource. The permission evaluator finds it by {@link #type()}; nothing in
 * identity changes.
 *
 * <h2>See also</h2>
 * {@link AccessPolicy}, {@code docs/patterns/adapter.md}.
 */
@SecondaryPort
@DesignPattern(pattern = Pattern.ADAPTER, role = "Target", doc = "docs/patterns/adapter.md")
@SolidPrinciple(value = Principle.DEPENDENCY_INVERSION, note = "Identity owns the question; the resource's module answers it.")
public interface ScopedResources {

    /** The {@code @type} this answers for, as used in {@code hasPermission(#id, '<type>', ...)}. */
    String type();

    /** How a problem names this type, for example "board" or "gadget instance". */
    String noun();

    /** The resource's {@code href}, for references to it such as a role assignment's scope. */
    String href(String id);

    /** The resource with this id, whichever organization it is in; empty when it does not exist. */
    Optional<ProtectedResource> find(String id);
}
