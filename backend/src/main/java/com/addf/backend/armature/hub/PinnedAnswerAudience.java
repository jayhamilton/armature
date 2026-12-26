package com.addf.backend.armature.hub;

import java.util.Set;

import com.addf.backend.armature.answer.AnswerPinned;
import com.addf.backend.armature.answer.PinnedAnswerFact;
import com.addf.backend.armature.answer.PinnedAnswerRefreshFailed;
import com.addf.backend.armature.answer.PinnedAnswerRefreshed;
import com.addf.backend.armature.answer.PinnedAnswerService;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.problem.ProblemException;
import org.springframework.stereotype.Component;

/** Pinned answer events reach only the person who pinned the answer, as the REST API does (SPEC-INC-09, 09b). */
@Component
class PinnedAnswerAudience implements HubAudience<PinnedAnswerFact> {

    private final PinnedAnswerService pinned;

    PinnedAnswerAudience(PinnedAnswerService pinned) {
        this.pinned = pinned;
    }

    @Override
    public Class<PinnedAnswerFact> events() {
        return PinnedAnswerFact.class;
    }

    @Override
    public Set<String> types() {
        return Set.of(AnswerPinned.TYPE, PinnedAnswerRefreshed.TYPE, PinnedAnswerRefreshFailed.TYPE);
    }

    @Override
    public String type(PinnedAnswerFact event) {
        return event.type();
    }

    @Override
    public String id(PinnedAnswerFact event) {
        return event.id().toString();
    }

    @Override
    public String source() {
        return "/armature/answer";
    }

    @Override
    public String subject(PinnedAnswerFact event) {
        return event.subject();
    }

    @Override
    public boolean reaches(PinnedAnswerFact event, Actor subscriber) {
        try {
            pinned.pinnedAnswer(subscriber, event.subject());
            return true;
        } catch (ProblemException notTheirs) {
            return false;
        }
    }
}
