package com.addf.backend.armature.answer;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.addf.backend.armature.datasource.DataSourceSpec;
import com.addf.backend.armature.datasource.GadgetDataService;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import com.addf.backend.armature.problem.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The only way answers are made and read (SPEC-INC-05, 05a). The assistant's {@code answer_with_gadget}
 * tool makes them; {@code /answer} reads them.
 *
 * <p>An answer's data is read once, when it is made, through {@link GadgetDataService#value}, the same
 * read and shaping every gadget's data goes through, so an answer shows exactly what its gadget will
 * show once pinned.
 */
@Service
public class AnswerService {

    private static final int MAX_QUESTION = 1_000;

    private final AnswerRepository answers;
    private final GadgetDataService data;
    private final JsonMapper json;
    private final Clock clock = Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));

    public AnswerService(AnswerRepository answers, GadgetDataService data, JsonMapper json) {
        this.answers = answers;
        this.data = data;
        this.json = json;
    }

    /**
     * Answers a question with a gadget: reads the gadget's data source now and keeps the answer.
     *
     * @throws InvalidRequestException when the question, the title, or the data source is missing
     * @throws com.addf.backend.armature.problem.ProblemException {@code data-source-invalid} or
     *         {@code data-source-unavailable} when the data cannot be read
     */
    public Answer answer(Actor actor, String question, AnswerGadget gadget) {
        List<FieldProblem> problems = new ArrayList<>();
        if (question == null || question.isBlank()) {
            problems.add(new FieldProblem("/question", "an answer needs the question it answers."));
        }
        if (gadget == null || gadget.type() == null || gadget.type().isBlank()) {
            problems.add(new FieldProblem("/gadget/type", "an answer needs a gadget type."));
        }
        if (gadget != null && !(gadget.dataSource() instanceof Map<?, ?>)) {
            problems.add(new FieldProblem("/gadget/properties/dataSource", "an answer reads its data from a data source."));
        }
        if (!problems.isEmpty()) {
            throw new InvalidRequestException(problems);
        }
        JsonNode value = data.value(new DataSourceSpec(json.valueToTree(gadget.dataSource())), actor.organizationId());
        String asked = question.strip();
        return answers.save(new Answer(UUID.randomUUID().toString(), actor.organizationId(), actor.userId(),
                asked.length() > MAX_QUESTION ? asked.substring(0, MAX_QUESTION) : asked, gadget, value,
                clock.instant()));
    }

    /** An answer the actor asked for; anyone else's is not found. */
    public Answer answer(Actor actor, String id) {
        return answers.findById(id)
                .filter(answer -> answer.authorId().equals(actor.userId())
                        && answer.organizationId().equals(actor.organizationId()))
                .orElseThrow(() -> new ResourceNotFoundException("answer", id));
    }

    /** The actor's own answers, newest first. */
    public List<Answer> answers(Actor actor) {
        return answers.findByAuthor(actor.organizationId(), actor.userId());
    }
}
