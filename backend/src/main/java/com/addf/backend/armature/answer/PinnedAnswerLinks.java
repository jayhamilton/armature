package com.addf.backend.armature.answer;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.board.Board;
import com.addf.backend.armature.board.BoardLinks;
import com.addf.backend.armature.board.BoardRepresentations;
import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import com.addf.backend.armature.problem.ProblemException;
import org.springframework.stereotype.Component;

/**
 * The HAL {@code _links} of answers and pinned answers (SPEC-INC-05, 05b). An answer offers
 * {@code arm:pin} while it is not pinned, and {@code arm:pinnedAnswer} after. A pinned answer links its
 * answer, and its board and gadget while the owner may read them, and offers {@code arm:refresh} only when
 * its state accepts a refresh.
 *
 * <h2>Pattern</h2>
 * Builder, as {@code BoardLinks}.
 *
 * <h2>Principle</h2>
 * Single responsibility: the one place that decides these links, asking the lifecycle the same question
 * {@link PinnedAnswerService} asks before it refreshes.
 *
 * <h2>Why here</h2>
 * The answer card in each host shows Pin and Refresh from these links alone (05c), and an agent learns
 * from them what it may do next.
 *
 * <h2>How to extend</h2>
 * A new client facing transition gets its relation here, offered from the state's allowed events.
 *
 * <h2>See also</h2>
 * {@code docs/api/link-relations.md}, {@code PinnedAnswerApiTest}.
 */
@Component
@DesignPattern(pattern = Pattern.BUILDER, role = "Builder", doc = "docs/patterns/builder.md")
@SolidPrinciple(value = Principle.SINGLE_RESPONSIBILITY, note = "The one place that decides an answer's links.")
public class PinnedAnswerLinks {

    private final PinnedAnswerService pinnedAnswers;
    private final BoardService boards;

    public PinnedAnswerLinks(PinnedAnswerService pinnedAnswers, BoardService boards) {
        this.pinnedAnswers = pinnedAnswers;
        this.boards = boards;
    }

    public Map<String, Object> answer(Actor actor, Answer answer) {
        Map<String, Object> links = new LinkedHashMap<>();
        String href = AnswerRepresentations.href(answer.id());
        links.put("self", Map.of("href", href));
        links.put("curies", List.of(BoardLinks.CURIE));
        pinnedAnswers.pinnedFrom(answer).ifPresentOrElse(
                pinned -> links.put("arm:pinnedAnswer", link(PinnedAnswerRepresentations.href(pinned.id()),
                        "Where this answer is pinned")),
                () -> links.put("arm:pin", link(href + "/pin", "Pin this answer to a board")));
        return links;
    }

    public Map<String, Object> pinnedAnswer(Actor actor, PinnedAnswer pinned) {
        Map<String, Object> links = new LinkedHashMap<>();
        String href = PinnedAnswerRepresentations.href(pinned.id());
        links.put("self", Map.of("href", href));
        links.put("curies", List.of(BoardLinks.CURIE));
        links.put("arm:answer", link(AnswerRepresentations.href(pinned.answerId()), "The answer it was pinned from"));
        try {
            Board board = boards.board(actor, pinned.boardId());
            links.put("arm:board", link(BoardRepresentations.boardHref(board.id()), "The board it is pinned to"));
            if (board.gadget(pinned.gadgetId()).isPresent()) {
                links.put("arm:gadgetInstance", link(BoardRepresentations.gadgetHref(pinned.gadgetId()),
                        "The pinned gadget"));
            }
        } catch (ProblemException gone) {
            // The board is gone or no longer readable: no links to it.
        }
        if (pinned.state().allowedEvents().contains(PinnedAnswerEvent.REFRESH)) {
            links.put("arm:refresh", link(href + "/refresh", "Refresh this answer now"));
        }
        return links;
    }

    private static Map<String, Object> link(String href, String title) {
        return Map.of("href", href, "title", title);
    }
}
