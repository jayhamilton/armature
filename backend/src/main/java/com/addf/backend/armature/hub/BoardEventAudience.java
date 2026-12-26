package com.addf.backend.armature.hub;

import java.util.Set;

import com.addf.backend.armature.board.BoardArchived;
import com.addf.backend.armature.board.BoardDiscarded;
import com.addf.backend.armature.board.BoardLifecycleEvent;
import com.addf.backend.armature.board.BoardLocked;
import com.addf.backend.armature.board.BoardPublished;
import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.board.BoardUnlocked;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.problem.ProblemException;
import org.springframework.stereotype.Component;

/** Board lifecycle events reach a subscriber who may read the board now (SPEC-INC-09, 09b). */
@Component
class BoardEventAudience implements HubAudience<BoardLifecycleEvent> {

    private final BoardService boards;

    BoardEventAudience(BoardService boards) {
        this.boards = boards;
    }

    @Override
    public Class<BoardLifecycleEvent> events() {
        return BoardLifecycleEvent.class;
    }

    @Override
    public Set<String> types() {
        return Set.of(BoardPublished.TYPE, BoardDiscarded.TYPE, BoardLocked.TYPE, BoardUnlocked.TYPE, BoardArchived.TYPE);
    }

    @Override
    public String type(BoardLifecycleEvent event) {
        return event.type();
    }

    @Override
    public String id(BoardLifecycleEvent event) {
        return event.id().toString();
    }

    @Override
    public String source() {
        return "/armature/board";
    }

    @Override
    public String subject(BoardLifecycleEvent event) {
        return event.subject();
    }

    @Override
    public boolean reaches(BoardLifecycleEvent event, Actor subscriber) {
        if (!event.organization().equals(subscriber.organizationId())) {
            return false;
        }
        try {
            boards.board(subscriber, event.subject());
            return true;
        } catch (ProblemException unreadable) {
            return false;
        }
    }
}
