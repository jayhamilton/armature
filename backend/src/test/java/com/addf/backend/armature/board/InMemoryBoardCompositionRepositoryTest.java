package com.addf.backend.armature.board;

import com.addf.backend.armature.board.internal.InMemoryBoardCompositionRepository;

/** The in memory adapter passes the composition repository contract. */
class InMemoryBoardCompositionRepositoryTest extends BoardCompositionRepositoryContract {

    @Override
    protected BoardCompositionRepository newRepository() {
        return new InMemoryBoardCompositionRepository();
    }
}
