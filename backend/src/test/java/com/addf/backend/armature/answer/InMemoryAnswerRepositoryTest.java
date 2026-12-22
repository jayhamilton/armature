package com.addf.backend.armature.answer;

import com.addf.backend.armature.answer.internal.InMemoryAnswerRepository;

/** The in memory adapter passes the answer repository contract. */
class InMemoryAnswerRepositoryTest extends AnswerRepositoryContract {

    @Override
    protected AnswerRepository newRepository() {
        return new InMemoryAnswerRepository();
    }
}
