package com.addf.backend.armature.channel;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.addf.backend.armature.answer.PinnedAnswer;
import com.addf.backend.armature.answer.PinnedAnswerRefreshed;
import com.addf.backend.armature.answer.PinnedAnswerRepository;
import com.addf.backend.armature.answer.RefreshCause;
import com.addf.backend.armature.board.Board;
import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.identity.ActingAs;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.problem.ProblemException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Tells the person who pinned an answer when its service changed it (SPEC-INC-09, 09c): a refresh caused by a pushed
 * change ({@link RefreshCause#PUSHED}) that changed the value. A scheduled refresh or one the person asked for tells
 * nobody, since nothing happened that they did not already expect or see. The notice names the question and the new
 * value, read as the person, and links to the board it is pinned on.
 */
@Component
class NoticeOnChange implements DisposableBean {

    static final String KIND = "answer.changed";

    private static final Logger log = LoggerFactory.getLogger(NoticeOnChange.class);

    private final PinnedAnswerRepository pinned;
    private final BoardService boards;
    private final ActorResolver actors;
    private final Notifier notifier;
    private final String linkBase;
    private final ExecutorService work = Executors.newVirtualThreadPerTaskExecutor();

    NoticeOnChange(PinnedAnswerRepository pinned, BoardService boards, ActorResolver actors, Notifier notifier,
            @Value("${armature.channel.link-base:${armature.identity.issuer}}") String linkBase) {
        this.pinned = pinned;
        this.boards = boards;
        this.actors = actors;
        this.notifier = notifier;
        this.linkBase = linkBase.endsWith("/") ? linkBase.substring(0, linkBase.length() - 1) : linkBase;
    }

    @TransactionalEventListener(fallbackExecution = true)
    void refreshed(PinnedAnswerRefreshed refreshed) {
        if (refreshed.changed() && RefreshCause.PUSHED.value().equals(refreshed.cause())) {
            work.submit(() -> {
                try {
                    tell(refreshed);
                } catch (RuntimeException e) {
                    log.warn("Telling the owner of pinned answer {} failed", refreshed.subject(), e);
                }
            });
        }
    }

    private void tell(PinnedAnswerRefreshed refreshed) {
        Optional<PinnedAnswer> answer = pinned.findById(refreshed.subject());
        Optional<Actor> owner = answer.flatMap(found -> actors.resolve(found.ownerId(), Map.of()));
        if (answer.isEmpty() || owner.isEmpty()) {
            return;
        }
        Notice notice = ActingAs.actor(owner.get(), () -> notice(answer.get(), owner.get()));
        notifier.notify(owner.get(), notice);
    }

    /** The notice, read as the owner: the board's and gadget's titles as they are now. */
    Notice notice(PinnedAnswer answer, Actor owner) {
        String boardTitle = "your board";
        String gadgetTitle = "Answer";
        try {
            Board board = boards.board(owner, answer.boardId());
            boardTitle = board.details().title();
            gadgetTitle = board.gadgets().stream().filter(gadget -> gadget.id().equals(answer.gadgetId())).findFirst()
                    .map(gadget -> gadget.title()).orElse(gadgetTitle);
        } catch (ProblemException unreadable) {
            // The notice still goes; its link leads to the board, which says why it cannot be read.
        }
        String value = ValueSummary.of(answer.value());
        return new Notice(KIND, Notice.Urgency.NORMAL, "Your pinned answer changed",
                "\u201c" + answer.question() + "\u201d now reads " + value + ".",
                List.of(new Notice.Item(gadgetTitle, value)),
                new Notice.Link(linkBase + "/board/" + answer.boardId(), "Open " + boardTitle));
    }

    @Override
    public void destroy() {
        work.shutdownNow();
    }
}
