package com.addf.backend.armature.board;

import java.util.List;
import java.util.Optional;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/**
 * Where boards are kept: whole aggregates in, whole aggregates out.
 *
 * <h2>Pattern</h2>
 * Adapter, from the domain's side: this is the port, and each storage technology is an adapter.
 *
 * <h2>Principle</h2>
 * Liskov substitution: every adapter passes the same {@code BoardRepositoryContract} test suite,
 * so {@link BoardService} cannot tell which one it has.
 *
 * <h2>Why here</h2>
 * Two adapters (ADR-0003): in memory, the zero setup demo default; and PostgreSQL through Spring
 * Data JDBC on the {@code postgres} profile (INC-01b).
 *
 * <h2>How to extend</h2>
 * Implement this interface as a {@code @SecondaryAdapter} and extend {@code BoardRepositoryContract}
 * in its test.
 *
 * <h2>See also</h2>
 * {@code docs/adr/0003-postgresql-spring-data-jdbc.md}.
 */
@SecondaryPort
@DesignPattern(pattern = Pattern.ADAPTER, role = "Target", doc = "docs/patterns/adapter.md")
@SolidPrinciple(value = Principle.LISKOV_SUBSTITUTION, note = "Every adapter passes BoardRepositoryContract.")
public interface BoardRepository {

    /** Every board, oldest first. */
    List<Board> findAll();

    /** One organization's boards, oldest first: the tenant's view (INC-01c). */
    List<Board> findAllInOrganization(String organizationId);

    Optional<Board> findById(String id);

    /** The board that holds the given gadget instance. */
    Optional<Board> findByGadgetInstanceId(String gadgetInstanceId);

    /**
     * Saves a board as a compare and set on its {@code version}: a board at version 1 is inserted
     * when no board has its id; any other board replaces the stored one only when the stored
     * version is exactly one lower. So a change computed from an old copy can never overwrite a
     * newer one, whichever adapter is in use.
     *
     * @throws BoardVersionConflictException when the stored board is not the one this change was
     *         made from (or a board with this id already exists, for version 1)
     */
    Board save(Board board);

    /** @return whether a board was removed */
    boolean deleteById(String id);
}
