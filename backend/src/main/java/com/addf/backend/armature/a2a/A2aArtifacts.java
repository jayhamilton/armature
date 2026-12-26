package com.addf.backend.armature.a2a;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.answer.Answer;
import com.addf.backend.armature.answer.AnswerRepresentations;
import com.addf.backend.armature.answer.PinnedAnswerLinks;
import com.addf.backend.armature.board.BoardChange;
import com.addf.backend.armature.board.BoardComposition;
import com.addf.backend.armature.board.BoardCompositionLinks;
import com.addf.backend.armature.board.BoardCompositionRepresentations;
import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.identity.ActingAs;
import com.addf.backend.armature.identity.Actor;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * The artifacts a proposal or an answer becomes, the same whether a skill made it from a data part or the assistant
 * made it from words (SPEC-INC-08, 08c): {@code board} and {@code composition} for a proposal, {@code gadget} for an
 * answer, each with absolute links the person (and so the peer) may follow.
 */
@Component
class A2aArtifacts {

    private static final TypeReference<Object> ANY = new TypeReference<>() {
    };

    private final BoardService boards;
    private final BoardCompositionLinks compositionLinks;
    private final BoardArtifacts boardArtifacts;
    private final PinnedAnswerLinks answerLinks;
    private final A2aLinks links;
    private final JsonMapper json;

    A2aArtifacts(BoardService boards, BoardCompositionLinks compositionLinks, BoardArtifacts boardArtifacts,
            PinnedAnswerLinks answerLinks, A2aLinks links, JsonMapper json) {
        this.boards = boards;
        this.compositionLinks = compositionLinks;
        this.boardArtifacts = boardArtifacts;
        this.answerLinks = answerLinks;
        this.links = links;
        this.json = json;
    }

    /** {@code board} (the board once applied, else the proposal) and {@code composition}. */
    List<SkillResult.Output> composition(Actor actor, BoardComposition composition) {
        boolean applied = composition.state().name().equals("APPLIED");
        return ActingAs.actor(actor, () -> List.of(
                SkillResult.Output.data("board", applied
                        ? boardArtifacts.board(actor, boards.board(actor, composition.boardId()))
                        : boardArtifacts.proposed(composition.proposal())),
                SkillResult.Output.data("composition", compositionData(actor, composition))));
    }

    /** {@code gadget}: the answer's gadget, the value read, and the links to the answer and to pin it. */
    SkillResult.Output gadget(Actor actor, Answer answer) {
        Map<String, Object> gadget = new LinkedHashMap<>();
        gadget.put("@type", answer.gadget().type());
        gadget.put("title", answer.gadget().title());
        gadget.put("properties", answer.gadget().properties());
        gadget.put("value", json.convertValue(answer.value(), ANY));
        gadget.put("answeredAt", answer.answeredAt().toString());
        gadget.put("href", links.absolute(AnswerRepresentations.href(answer.id())));
        gadget.put("links", ActingAs.actor(actor, () -> links.hrefs(answerLinks.answer(actor, answer))));
        return SkillResult.Output.data("gadget", gadget);
    }

    private Map<String, Object> compositionData(Actor actor, BoardComposition composition) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("@type", "BoardComposition");
        data.put("id", composition.id());
        data.put("href", links.absolute(BoardCompositionRepresentations.href(composition.id())));
        data.put("state", composition.state().name());
        data.put("newBoard", composition.newBoard());
        data.put("changes", composition.changes().stream().map(A2aArtifacts::change).toList());
        data.put("links", links.hrefs(compositionLinks.composition(actor, composition)));
        return data;
    }

    private static Map<String, Object> change(BoardChange change) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("op", change.op());
        if (change.title() != null) {
            entry.put("title", change.title());
        }
        if (change.row() != null) {
            entry.put("row", change.row());
        }
        if (change.to() != null) {
            entry.put("to", change.to());
        }
        return entry;
    }
}
