package com.addf.backend.armature.a2a;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.addf.backend.armature.identity.AccessPolicy;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Permission;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import com.addf.backend.armature.problem.NotPermittedException;
import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;
import io.a2a.server.agentexecution.AgentExecutor;
import io.a2a.server.agentexecution.RequestContext;
import io.a2a.server.events.EventQueue;
import io.a2a.server.tasks.TaskUpdater;
import io.a2a.spec.DataPart;
import io.a2a.spec.JSONRPCError;
import io.a2a.spec.Message;
import io.a2a.spec.Part;
import io.a2a.spec.Task;
import io.a2a.spec.TaskNotCancelableError;
import io.a2a.spec.TaskState;
import io.a2a.spec.TextPart;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Turns one A2A message into a task: finds the skill it asks for, runs it as the caller, and puts what the skill
 * returns on the task as artifacts. The SDK's request handler calls it on its own threads, with the caller in the
 * call context ({@link A2aController#CALLER}).
 *
 * <h2>Pattern</h2>
 * Strategy with registry: the context that looks up a {@link SkillHandler} by the id the message names.
 *
 * <h2>Principle</h2>
 * Open/Closed: a new skill is a new handler; this class does not change.
 *
 * <h2>Why here</h2>
 * The SDK's {@code AgentExecutor} is the one place a request becomes task events; keeping the skill lookup here keeps
 * the protocol (task states, artifacts) apart from what each skill does.
 *
 * <h2>How to extend</h2>
 * Add a {@link SkillHandler}. A refusal is a {@link ProblemException}: the task fails with its detail and help link.
 *
 * <h2>See also</h2>
 * SPEC-INC-08, {@code docs/patterns/strategy-registry.md}.
 */
@Component
@DesignPattern(pattern = Pattern.STRATEGY_REGISTRY, role = "Context", doc = "docs/patterns/strategy-registry.md")
@SolidPrinciple(value = Principle.OPEN_CLOSED, note = "Finds skills by id; a new skill needs no change here.")
class ArmatureAgentExecutor implements AgentExecutor {

    private static final Logger log = LoggerFactory.getLogger(ArmatureAgentExecutor.class);

    /** Where a message names its skill, in its metadata or in its data part. */
    static final String SKILL = "skill";

    private final Map<String, SkillHandler> skills;
    private final A2aTaskOwners owners;
    private final A2aLinks links;
    private final AccessPolicy access;
    private final RequestInWords words;

    ArmatureAgentExecutor(List<SkillHandler> skills, A2aTaskOwners owners, A2aLinks links, AccessPolicy access,
            RequestInWords words) {
        this.skills = skills.stream().collect(Collectors.toMap(skill -> skill.skill().id(), Function.identity(),
                (first, second) -> {
                    throw new IllegalStateException("Two handlers for skill " + first.skill().id());
                }, LinkedHashMap::new));
        this.owners = owners;
        this.links = links;
        this.access = access;
        this.words = words;
    }

    /**
     * One move of an A2A task that this executor makes, from {@code from} ({@code null} for a new task) to {@code to},
     * named for what causes it. {@link #MOVES} lists them all, in the order {@link #execute} and {@link #cancel} make
     * them; the A2A task state diagram is written from that list ({@code A2aTaskStatesTest}).
     */
    record Move(TaskState from, TaskState to, String cause) {
    }

    /** Every move of a task this executor makes. Tasks finish within the request, so cancel rarely finds one working. */
    static final List<Move> MOVES = List.of(
            new Move(null, TaskState.SUBMITTED, "message/send"),
            new Move(TaskState.SUBMITTED, TaskState.WORKING, "start work"),
            new Move(TaskState.WORKING, TaskState.COMPLETED, "skill done, artifacts added"),
            new Move(TaskState.WORKING, TaskState.FAILED, "refused or failed, problem and help link"),
            new Move(TaskState.SUBMITTED, TaskState.CANCELED, "tasks/cancel"),
            new Move(TaskState.WORKING, TaskState.CANCELED, "tasks/cancel"));

    /** The registered skills, in the order the agent card lists them. */
    List<SkillHandler> skills() {
        return List.copyOf(skills.values());
    }

    @Override
    public void execute(RequestContext context, EventQueue queue) throws JSONRPCError {
        TaskUpdater updater = new TaskUpdater(context, queue);
        Actor actor = (Actor) context.getCallContext().getState().get(A2aController.CALLER);
        owners.started(context.getTaskId(), actor);
        if (context.getTask() == null) {
            updater.submit();
        }
        updater.startWork();
        try {
            SkillRequest request = SkillRequest.of(context.getMessage());
            SkillResult result = request.inWords() && (request.skill() == null || skills.containsKey(request.skill()))
                    ? words.answer(actor, request.text(), request.skill())
                    : skill(request, actor);
            for (SkillResult.Output output : result.artifacts()) {
                updater.addArtifact(parts(output), UUID.randomUUID().toString(), output.name(), null);
            }
            updater.complete(updater.newAgentMessage(List.of(new TextPart(result.summary())), null));
        } catch (ProblemException problem) {
            updater.fail(updater.newAgentMessage(List.of(new TextPart(problem.detail())), problem(problem)));
        } catch (RuntimeException unexpected) {
            log.warn("A2A task {} failed", context.getTaskId(), unexpected);
            updater.fail(updater.newAgentMessage(List.of(new TextPart("Armature could not carry out the request.")),
                    Map.of("problem", "internal-error")));
        }
    }

    /** A request with a skill's input in a data part: the skill's handler, once the peer is known to hold its scopes. */
    private SkillResult skill(SkillRequest request, Actor actor) {
        SkillHandler handler = Optional.ofNullable(request.skill()).map(skills::get).orElseThrow(() ->
                new ProblemException(ProblemType.INVALID_REQUEST, request.skill() == null
                        ? "Name a skill: put \"skill\" in the message's metadata or its data part, or ask in words. "
                                + "Skills: " + String.join(", ", skills.keySet()) + "."
                        : "Armature has no skill '" + request.skill() + "'. Skills: "
                                + String.join(", ", skills.keySet()) + "."));
        for (Permission needed : handler.peerNeeds(request.input())) {
            if (!access.peerGrants(actor, needed)) {
                throw new NotPermittedException("The agent acting for this person was not granted '"
                        + needed.code() + "', which " + handler.skill().id() + " needs here. Ask for that scope "
                        + "when exchanging the person's token.");
            }
        }
        return handler.handle(actor, request.input());
    }

    @Override
    public void cancel(RequestContext context, EventQueue queue) throws JSONRPCError {
        Task task = context.getTask();
        if (task == null || task.getStatus().state().isFinal()) {
            throw new TaskNotCancelableError();
        }
        new TaskUpdater(context, queue).cancel();
    }

    private static List<Part<?>> parts(SkillResult.Output output) {
        List<Part<?>> parts = new ArrayList<>();
        if (output.text() != null) {
            parts.add(new TextPart(output.text()));
        }
        if (output.data() != null) {
            parts.add(new DataPart(output.data()));
        }
        return parts;
    }

    /** The problem's slug and help page, so a peer can tell refusals apart and point its user to the page. */
    private Map<String, Object> problem(ProblemException problem) {
        return Map.of("problem", problem.type().slug(), "help", links.absolute(problem.type().helpHref()));
    }

    /**
     * What a message asks for: the skill it names, and the input from its data part.
     *
     * @param text the message's text parts, joined, for requests in words (SPEC-INC-08, 08c)
     */
    record SkillRequest(String skill, Map<String, Object> input, String text) {

        /** No data part, but words: the assistant answers it (08c). */
        boolean inWords() {
            return input.isEmpty() && !text.isEmpty();
        }

        static SkillRequest of(Message message) {
            Map<String, Object> input = new LinkedHashMap<>();
            StringBuilder text = new StringBuilder();
            for (Part<?> part : message.getParts()) {
                if (part instanceof DataPart data && input.isEmpty() && data.getData() != null) {
                    input.putAll(data.getData());
                } else if (part instanceof TextPart words && words.getText() != null) {
                    text.append(text.isEmpty() ? "" : "\n").append(words.getText());
                }
            }
            Object named = message.getMetadata() == null ? null : message.getMetadata().get(SKILL);
            Object inData = input.remove(SKILL);
            String skill = named instanceof String fromMetadata ? fromMetadata
                    : inData instanceof String fromData ? fromData : null;
            return new SkillRequest(skill, input, text.toString().strip());
        }
    }
}
