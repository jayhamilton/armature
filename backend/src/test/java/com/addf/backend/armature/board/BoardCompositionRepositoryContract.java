package com.addf.backend.armature.board;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.board.BoardProposal.ProposedGadget;
import com.addf.backend.armature.board.BoardProposal.ProposedRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * What every {@link BoardCompositionRepository} adapter must do. Each adapter's test extends this class
 * and supplies a fresh, empty repository.
 */
public abstract class BoardCompositionRepositoryContract {

    private static final Instant NOW = Instant.parse("2026-12-21T12:00:00Z");

    private BoardCompositionRepository repository;

    protected abstract BoardCompositionRepository newRepository();

    @BeforeEach
    void freshRepository() {
        repository = newRepository();
    }

    @Test
    void aCompositionLoadsWithItsProposalDiffAndPreviousBoard() {
        BoardComposition proposed = repository.save(composition("one", "alice", NOW));
        BoardComposition applied = proposed.transitioned(new CompositionState.Applied(), NOW.plusSeconds(1),
                proposed.proposal(), 2);
        repository.save(applied);

        BoardComposition loaded = repository.findById("one").orElseThrow();
        assertThat(loaded).isEqualTo(applied);
        assertThat(loaded.proposal().rows().getFirst().gadgets().getFirst().properties()).containsEntry("limit", 5);
        assertThat(loaded.changes()).extracting(BoardChange::op).containsExactly("addRow", "addGadget");
    }

    @Test
    void aSaveFromAnOlderVersionIsRefused() {
        BoardComposition proposed = repository.save(composition("one", "alice", NOW));
        repository.save(proposed.transitioned(new CompositionState.Rejected(), NOW));
        assertThatThrownBy(() -> repository.save(proposed.transitioned(new CompositionState.Applied(), NOW)))
                .isInstanceOf(CompositionChangedException.class);
        assertThatThrownBy(() -> repository.save(composition("one", "alice", NOW)))
                .isInstanceOf(CompositionChangedException.class);
    }

    @Test
    void anAuthorSeesOnlyTheirOwnNewestFirst() {
        repository.save(composition("old", "alice", NOW));
        repository.save(composition("new", "alice", NOW.plusSeconds(60)));
        repository.save(composition("bobs", "bob", NOW));
        assertThat(repository.findByAuthor("org", "alice")).extracting(BoardComposition::id).containsExactly("new", "old");
        assertThat(repository.findByAuthor("other", "alice")).isEmpty();
    }

    private static BoardComposition composition(String id, String author, Instant when) {
        BoardProposal proposal = new BoardProposal("Proposed", null, List.of(new ProposedRow("r", "one_col",
                List.of(new ProposedGadget("g", "TableComponent", "Top accounts", 0, Map.of("limit", 5))))));
        return BoardComposition.propose(id, "org", author, "board-" + id, null, proposal,
                new CompositionState.Proposed(), when);
    }
}
