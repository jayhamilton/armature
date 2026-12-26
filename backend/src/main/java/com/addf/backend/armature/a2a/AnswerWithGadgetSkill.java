package com.addf.backend.armature.a2a;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.agent.AgentActions;
import com.addf.backend.armature.answer.AnswerRepresentations;
import com.addf.backend.armature.answer.PinnedAnswerLinks;
import com.addf.backend.armature.identity.ActingAs;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Permission;
import io.a2a.spec.AgentSkill;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code answer-with-gadget}: reads one data view now for the person, exactly as the assistant's
 * {@code answer_with_gadget} tool does, and hands back the gadget that shows it, with the value read and the link to
 * pin it to a board, where it keeps itself current (INC-05).
 */
@Component
class AnswerWithGadgetSkill implements SkillHandler {

    static final String ID = "answer-with-gadget";

    private static final TypeReference<Object> ANY = new TypeReference<>() {
    };

    private final AgentActions actions;
    private final PinnedAnswerLinks answerLinks;
    private final A2aLinks links;
    private final JsonMapper json;

    AnswerWithGadgetSkill(AgentActions actions, PinnedAnswerLinks answerLinks, A2aLinks links, JsonMapper json) {
        this.actions = actions;
        this.answerLinks = answerLinks;
        this.links = links;
        this.json = json;
    }

    @Override
    public AgentSkill skill() {
        return new AgentSkill(ID, "Answer with a gadget",
                "Answers a question about the person's services or bill from one of Armature's data views, read "
                        + "now, as a gadget: its type, title, and properties (with the data source, so it can be "
                        + "drawn again), the value read, and a link to pin it to one of the person's boards.",
                List.of("answer", "data", "gadget"),
                List.of("How much does my customer owe?",
                        "{\"skill\":\"answer-with-gadget\",\"question\":\"What is the balance?\",\"view\":\"billing-balance\"}"),
                List.of("application/json"), List.of("application/json", "text/plain"), null);
    }

    @Override
    public List<Permission> scopes() {
        return List.of(Permission.ANSWER_PIN);
    }

    @Override
    public SkillResult handle(Actor actor, Map<String, Object> data) {
        SkillInput input = new SkillInput(ID, data);
        String question = input.required("question");
        AgentActions.Answered answered = actions.answer(actor, question, input.required("view"),
                input.optional("title"), input.optional("type"));
        Map<String, Object> gadget = new LinkedHashMap<>();
        gadget.put("@type", answered.componentType());
        gadget.put("title", answered.title());
        gadget.put("properties", answered.properties());
        gadget.put("value", json.convertValue(answered.answer().value(), ANY));
        gadget.put("answeredAt", answered.answer().answeredAt().toString());
        gadget.put("href", links.absolute(AnswerRepresentations.href(answered.answer().id())));
        gadget.put("links", ActingAs.actor(actor, () -> links.hrefs(answerLinks.answer(actor, answered.answer()))));
        String summary = "Read \"" + answered.view().title() + "\" for: " + question;
        return new SkillResult(List.of(
                SkillResult.Output.data("gadget", gadget),
                SkillResult.Output.text("summary", summary + ". The gadget holds the value; pin it to keep it current.")),
                summary);
    }
}
