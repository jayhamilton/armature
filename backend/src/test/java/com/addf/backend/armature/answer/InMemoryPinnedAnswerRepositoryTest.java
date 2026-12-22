package com.addf.backend.armature.answer;

import com.addf.backend.armature.answer.internal.InMemoryPinnedAnswerRepository;

/** The in memory adapter passes the pinned answer repository contract. */
class InMemoryPinnedAnswerRepositoryTest extends PinnedAnswerRepositoryContract {

    @Override
    protected PinnedAnswerRepository newRepository() {
        return new InMemoryPinnedAnswerRepository();
    }
}
