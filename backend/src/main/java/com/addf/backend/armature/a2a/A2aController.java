package com.addf.backend.armature.a2a;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.a2a.server.ServerCallContext;
import io.a2a.server.auth.User;
import io.a2a.spec.CancelTaskRequest;
import io.a2a.spec.GetTaskRequest;
import io.a2a.spec.InvalidParamsError;
import io.a2a.spec.InvalidRequestError;
import io.a2a.spec.JSONParseError;
import io.a2a.spec.JSONRPCError;
import io.a2a.spec.MessageSendParams;
import io.a2a.spec.MethodNotFoundError;
import io.a2a.spec.SendMessageRequest;
import io.a2a.spec.TaskIdParams;
import io.a2a.spec.TaskNotFoundError;
import io.a2a.spec.TaskQueryParams;
import io.a2a.util.Utils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Armature's A2A endpoints: the agent card, and JSON-RPC 2.0 at {@value #PATH} for {@code message/send},
 * {@code tasks/get}, and {@code tasks/cancel} (SPEC-INC-08).
 *
 * <p>Bodies are read and written with the A2A SDK's own mapper: its spec types (parts, events, errors) carry Jackson 2
 * annotations and deserializers that the application's Jackson 3 mapper does not apply. The caller is a peer agent
 * acting for a person, named by a token Armature's issuer exchanged for it (SPEC-INC-08, 08b; anyone else is
 * {@code delegation-required}); it goes to the executor in the call context, and a task is only ever the caller's ({@link A2aTaskOwners}).
 * Faults in the protocol (bad JSON, an unknown method, a task that is not the caller's) are JSON-RPC errors; a
 * request Armature refuses fails its task, with the problem's help link.
 */
@PrimaryAdapter
@RestController
@Tag(name = "A2A agent", description = "Armature as an A2A agent: agent card and JSON-RPC for peer agents (SPEC-INC-08)")
public class A2aController {

    public static final String PATH = "/a2a";
    public static final String CARD = "/.well-known/agent-card.json";

    /** Where the call context carries the caller ({@link Actor}) to the executor. */
    static final String CALLER = "armature.actor";

    private static final ObjectMapper JSON = Utils.OBJECT_MAPPER;

    private final A2aServer server;
    private final A2aTaskOwners owners;
    private final ArmatureAgentCard card;

    A2aController(A2aServer server, A2aTaskOwners owners, ArmatureAgentCard card) {
        this.server = server;
        this.owners = owners;
        this.card = card;
    }

    @Operation(summary = "Armature's A2A agent card",
            description = "Who Armature is as an agent, where to send JSON-RPC, its skills, and how to authenticate.")
    @GetMapping(value = CARD, produces = MediaType.APPLICATION_JSON_VALUE)
    public String agentCard() throws Exception {
        return JSON.writeValueAsString(card.card());
    }

    @Operation(summary = "Send an A2A JSON-RPC request",
            description = "message/send, tasks/get, or tasks/cancel, as A2A 0.3 defines them. A message names its "
                    + "skill in metadata.skill or in its data part; see the agent card for each skill's input.")
    @PostMapping(value = PATH, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public String jsonRpc(Actor actor, @RequestBody String body) throws Exception {
        if (actor.peer() == null) {
            throw new ProblemException(ProblemType.DELEGATION_REQUIRED, "This token names a person but no agent "
                    + "acting for them. A peer agent exchanges the person's token, with its own as the actor token, "
                    + "for one that names both; the agent card's security scheme says how.");
        }
        JsonNode request;
        try {
            request = JSON.readTree(body);
        } catch (Exception notJson) {
            return error(null, new JSONParseError());
        }
        JsonNode id = request == null ? null : request.get("id");
        try {
            if (request == null || !request.isObject() || !"2.0".equals(request.path("jsonrpc").asText())
                    || !request.path("method").isTextual() || id != null && !(id.isTextual() || id.isNumber() || id.isNull())) {
                throw new InvalidRequestError();
            }
            ServerCallContext context = new ServerCallContext(new A2aUser(actor), new HashMap<>(Map.of(CALLER, actor)),
                    Set.of());
            Object result = switch (request.get("method").asText()) {
                case SendMessageRequest.METHOD -> send(params(request, MessageSendParams.class), actor, context);
                case GetTaskRequest.METHOD -> get(params(request, TaskQueryParams.class), actor, context);
                case CancelTaskRequest.METHOD -> cancel(params(request, TaskIdParams.class), actor, context);
                default -> throw new MethodNotFoundError();
            };
            ObjectNode response = JSON.createObjectNode().put("jsonrpc", "2.0");
            response.set("id", id);
            response.set("result", JSON.valueToTree(result));
            return JSON.writeValueAsString(response);
        } catch (JSONRPCError error) {
            return error(id, error);
        }
    }

    private Object send(MessageSendParams params, Actor actor, ServerCallContext context) throws JSONRPCError {
        String taskId = params.message().getTaskId();
        if (taskId != null && !owners.owns(taskId, actor)) {
            throw new TaskNotFoundError();
        }
        return server.handler().onMessageSend(params, context);
    }

    private Object get(TaskQueryParams params, Actor actor, ServerCallContext context) throws JSONRPCError {
        if (!owners.owns(params.id(), actor)) {
            throw new TaskNotFoundError();
        }
        return server.handler().onGetTask(params, context);
    }

    private Object cancel(TaskIdParams params, Actor actor, ServerCallContext context) throws JSONRPCError {
        if (!owners.owns(params.id(), actor)) {
            throw new TaskNotFoundError();
        }
        return server.handler().onCancelTask(params, context);
    }

    private static <T> T params(JsonNode request, Class<T> type) throws JSONRPCError {
        JsonNode params = request.get("params");
        if (params == null || !params.isObject()) {
            throw new InvalidParamsError();
        }
        try {
            return JSON.treeToValue(params, type);
        } catch (Exception wrongShape) {
            throw new InvalidParamsError("Invalid params: " + wrongShape.getMessage());
        }
    }

    private static String error(JsonNode id, JSONRPCError error) throws Exception {
        ObjectNode response = JSON.createObjectNode().put("jsonrpc", "2.0");
        response.set("id", id);
        ObjectNode body = response.putObject("error").put("code", error.getCode()).put("message", error.getMessage());
        if (error.getData() != null) {
            body.set("data", JSON.valueToTree(error.getData()));
        }
        return JSON.writeValueAsString(response);
    }

    /** The caller as the SDK sees it: always signed in, named by the person's user id and the peer acting for them. */
    private record A2aUser(Actor actor) implements User {

        @Override
        public boolean isAuthenticated() {
            return true;
        }

        @Override
        public String getUsername() {
            return actor.userId() + " via " + actor.peer().clientId();
        }
    }
}
