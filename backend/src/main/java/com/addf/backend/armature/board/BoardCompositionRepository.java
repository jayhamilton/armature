package com.addf.backend.armature.board;

import java.util.List;
import java.util.Optional;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/**
 * Where board compositions are kept: in memory by default, PostgreSQL on the {@code postgres} profile.
 *
 * <h2>Pattern</h2>
 * Adapter, from the domain's side: this is the port.
 *
 * <h2>Principle</h2>
 * Liskov substitution: both adapters pass {@code BoardCompositionRepositoryContract}.
 *
 * <h2>Why here</h2>
 * Two adapters, as for boards (ADR-0003): a composition must outlive the process when boards do.
 *
 * <h2>How to extend</h2>
 * Implement this interface as a {@code @SecondaryAdapter} and extend the contract test.
 *
 * <h2>See also</h2>
 * {@link BoardRepository}, {@code docs/patterns/adapter.md}.
 */
@SecondaryPort
@DesignPattern(pattern = Pattern.ADAPTER, role = "Target", doc = "docs/patterns/adapter.md")
@SolidPrinciple(value = Principle.LISKOV_SUBSTITUTION, note = "Every adapter passes BoardCompositionRepositoryContract.")
public interface BoardCompositionRepository {

    Optional<BoardComposition> findById(String id);

    /** One person's compositions in one organization, newest first. */
    List<BoardComposition> findByAuthor(String organizationId, String authorId);

    /**
     * Saves as a compare and set on {@code version}, like {@link BoardRepository#save}: version 1 is
     * inserted when the id is free; any other version replaces the stored one only when it is one lower.
     *
     * @throws CompositionChangedException when the stored composition is not the one this change was made from
     */
    BoardComposition save(BoardComposition composition);
}
