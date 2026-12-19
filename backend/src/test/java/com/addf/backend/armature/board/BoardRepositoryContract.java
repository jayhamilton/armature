package com.addf.backend.armature.board;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * What every {@link BoardRepository} adapter must do (Liskov substitution, plan "SOLID, applied
 * concretely"). Each adapter's test extends this class and supplies a fresh, empty repository:
 * {@code InMemoryBoardRepositoryTest} and {@code JdbcBoardRepositoryTest} (PostgreSQL).
 */
public abstract class BoardRepositoryContract {

    private static final Instant NOW = Instant.parse("2026-10-25T12:00:00Z");

    private BoardRepository repository;

    /** A new, empty repository for each test. */
    protected abstract BoardRepository newRepository();

    @BeforeEach
    void freshRepository() {
        repository = newRepository();
    }

    @Test
    void aSavedBoardLoadsWithItsRowsAndGadgetsAsOneUnit() {
        Board board = repository.save(board("one")).withGadgetPlaced(
                new GadgetInstance("g", "BarChartGadget", "Usage", "r", 1, 0, Map.of("showLegend", true)), NOW);
        repository.save(board);

        Board loaded = repository.findById("one").orElseThrow();
        assertThat(loaded).isEqualTo(board);
        assertThat(loaded.gadget("g").orElseThrow().properties()).containsEntry("showLegend", true);
    }

    @Test
    void saveReplacesTheBoardWithTheSameId() {
        repository.save(board("one"));
        repository.save(board("one").withDetails(new BoardDetails("Renamed", null, null, null), NOW));
        assertThat(repository.findAll()).singleElement()
                .satisfies(board -> assertThat(board.details().title()).isEqualTo("Renamed"));
    }

    @Test
    void findAllReturnsOldestFirst() {
        repository.save(board("first"));
        repository.save(board("second"));
        assertThat(repository.findAll()).extracting(Board::id).containsExactly("first", "second");
    }

    @Test
    void findsTheBoardHoldingAGadgetInstance() {
        repository.save(board("other"));
        repository.save(repository.save(board("holder")).withGadgetPlaced(
                new GadgetInstance("g", "TableGadget", "Bills", "r", 0, 0, Map.of()), NOW));
        assertThat(repository.findByGadgetInstanceId("g")).map(Board::id).hasValue("holder");
        assertThat(repository.findByGadgetInstanceId("missing")).isEmpty();
    }

    @Test
    void deleteReportsWhetherABoardWasRemoved() {
        repository.save(board("one"));
        assertThat(repository.deleteById("one")).isTrue();
        assertThat(repository.deleteById("one")).isFalse();
        assertThat(repository.findById("one")).isEmpty();
    }

    @Test
    void findAllBreaksTiesInInsertionOrder() {
        repository.save(board("zulu"));
        repository.save(board("alpha"));
        assertThat(repository.findAll()).extracting(Board::id).containsExactly("zulu", "alpha");
    }

    @Test
    void findAllLoadsWholeAggregates() {
        repository.save(repository.save(board("one")).withGadgetPlaced(
                new GadgetInstance("g", "TableGadget", "Bills", "r", 0, 0, Map.of("pageSize", 10)), NOW));
        assertThat(repository.findAll()).singleElement()
                .satisfies(board -> assertThat(board.gadget("g")).isPresent());
    }

    @Test
    void aSaveMadeFromAnOlderCopyIsRefused() {
        Board original = repository.save(board("one"));
        Board first = repository.save(original.withDetails(new BoardDetails("First", null, null, null), NOW));
        Board second = original.withDetails(new BoardDetails("Second", null, null, null), NOW);

        assertThatThrownBy(() -> repository.save(second)).isInstanceOf(BoardVersionConflictException.class)
                .hasMessageContaining("version 2");
        assertThat(repository.findById("one")).hasValue(first);
    }

    @Test
    void aSaveThatSkipsAVersionIsRefused() {
        Board original = repository.save(board("one"));
        Board skipped = original.withDetails(new BoardDetails("Two", null, null, null), NOW)
                .withDetails(new BoardDetails("Three", null, null, null), NOW);
        assertThatThrownBy(() -> repository.save(skipped)).isInstanceOf(BoardVersionConflictException.class);
        assertThat(repository.findById("one")).hasValue(original);
    }

    @Test
    void aSecondNewBoardWithTheSameIdIsRefused() {
        repository.save(board("one"));
        assertThatThrownBy(() -> repository.save(board("one"))).isInstanceOf(BoardVersionConflictException.class);
    }

    @Test
    void aChangeToABoardThatWasNeverSavedIsRefused() {
        Board unsaved = board("ghost").withDetails(new BoardDetails("Changed", null, null, null), NOW);
        assertThatThrownBy(() -> repository.save(unsaved)).isInstanceOf(BoardVersionConflictException.class);
        assertThat(repository.findById("ghost")).isEmpty();
    }

    @Test
    void everyStateAndLayoutReadsBackAsSaved() {
        for (BoardState state : List.of(new Draft(), new Published(), new Locked(), new Archived())) {
            String id = "board-" + state.name();
            Board board = new Board(id, new BoardDetails("All layouts", "d", "star", "narrow"), state, 1, NOW, NOW,
                    Arrays.stream(RowLayout.values())
                            .map(layout -> new BoardRow(id + "-" + layout.value(), layout)).toList(),
                    List.of());
            repository.save(board);
            assertThat(repository.findById(id)).hasValue(board);
        }
    }

    private static Board board(String id) {
        return Board.create(id, new BoardDetails("Board " + id, null, null, null), new Draft(),
                List.of(new BoardRow("r", RowLayout.TWO_COL_EQUAL)), NOW);
    }
}
