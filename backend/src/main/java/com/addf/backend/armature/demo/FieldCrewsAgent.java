package com.addf.backend.armature.demo;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.a2a.server.ServerCallContext;
import io.a2a.server.agentexecution.AgentExecutor;
import io.a2a.server.agentexecution.RequestContext;
import io.a2a.server.events.EventQueue;
import io.a2a.server.events.InMemoryQueueManager;
import io.a2a.server.requesthandlers.DefaultRequestHandler;
import io.a2a.server.requesthandlers.RequestHandler;
import io.a2a.server.tasks.InMemoryPushNotificationConfigStore;
import io.a2a.server.tasks.InMemoryTaskStore;
import io.a2a.server.tasks.TaskUpdater;
import io.a2a.spec.AgentCapabilities;
import io.a2a.spec.AgentCard;
import io.a2a.spec.AgentSkill;
import io.a2a.spec.DataPart;
import io.a2a.spec.JSONRPCError;
import io.a2a.spec.MessageSendParams;
import io.a2a.spec.TextPart;
import io.a2a.util.Utils;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * <em>Field crews</em>, the demo's third party A2A agent (SPEC-INC-08, 08d): a service another team runs, written
 * only with the A2A Java SDK, that says which repair crews can come out and when. It runs inside the demo backend at
 * {@value #PATH}, its card at {@value #CARD}, as Outage map's MCP server does, so the demo stays one command.
 *
 * <p>One skill, {@code crew-availability}: the crews, their area, whether they are free, and their next slot; with
 * {@code { "area": ... }} only that area's. While the fiber near the main office is cut, the north crew is out on it.
 * Nothing here uses Armature's types: it is told whether the fiber is down, as a real service would know from its own
 * dispatch system, so Armature reaches it exactly as it would reach another organization's agent.
 */
public final class FieldCrewsAgent implements AutoCloseable {

    /** Where the agent answers JSON-RPC. */
    public static final String PATH = "/demo/a2a/field-crews";

    /** Where its agent card is. */
    public static final String CARD = PATH + "/.well-known/agent-card.json";

    static final String SKILL = "crew-availability";

    private static final ObjectMapper JSON = Utils.OBJECT_MAPPER;

    private final BooleanSupplier fiberDown;
    private final ExecutorService pool = Executors.newFixedThreadPool(2, task -> {
        Thread thread = new Thread(task, "field-crews-agent");
        thread.setDaemon(true);
        return thread;
    });
    private final RequestHandler handler;

    /** @param fiberDown whether the fiber near the main office is cut now */
    public FieldCrewsAgent(BooleanSupplier fiberDown) {
        this.fiberDown = fiberDown;
        InMemoryTaskStore tasks = new InMemoryTaskStore();
        this.handler = DefaultRequestHandler.create(new Executor(), tasks, new InMemoryQueueManager(tasks),
                new InMemoryPushNotificationConfigStore(), task -> {
                }, pool);
    }

    /** The servlet that serves the card and the JSON-RPC endpoint. */
    public HttpServlet servlet() {
        return new HttpServlet() {
            @Override
            protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
                if (!request.getRequestURI().endsWith("/.well-known/agent-card.json")) {
                    response.sendError(404);
                    return;
                }
                write(response, JSON.writeValueAsString(card(base(request))));
            }

            @Override
            protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
                write(response, jsonRpc(request.getInputStream().readAllBytes()));
            }
        };
    }

    AgentCard card(String base) {
        return new AgentCard.Builder()
                .name("Field crews")
                .description("Which repair crews can come out, where, and when.")
                .url(base + PATH)
                .version("1.0.0")
                .capabilities(new AgentCapabilities(false, false, false, List.of()))
                .defaultInputModes(List.of("application/json"))
                .defaultOutputModes(List.of("application/json"))
                .skills(List.of(new AgentSkill(SKILL, "Crew availability",
                        "The repair crews, their area, whether they are free now, and their next free slot. Input "
                                + "{ \"area\" } to see one area's crews.",
                        List.of("crews", "repair"), List.of("{\"area\":\"North\"}"), List.of("application/json"),
                        List.of("application/json"), null)))
                .build();
    }

    private String jsonRpc(byte[] body) throws IOException {
        JsonNode request = JSON.readTree(body);
        ObjectNode response = JSON.createObjectNode().put("jsonrpc", "2.0");
        response.set("id", request.get("id"));
        try {
            if (!"message/send".equals(request.path("method").asText())) {
                throw new JSONRPCError(-32601, "Method not found", null);
            }
            MessageSendParams params = JSON.treeToValue(request.get("params"), MessageSendParams.class);
            response.set("result", JSON.valueToTree(handler.onMessageSend(params,
                    new ServerCallContext(null, new HashMap<>(), Set.of()))));
        } catch (JSONRPCError error) {
            response.putObject("error").put("code", error.getCode()).put("message", error.getMessage());
        }
        return JSON.writeValueAsString(response);
    }

    private List<Map<String, Object>> crews(String area) {
        boolean outage = fiberDown.getAsBoolean();
        List<Map<String, Object>> crews = List.of(
                crew("North crew", "North", !outage, outage ? "Tomorrow 08:00" : "Today 13:00"),
                crew("South crew", "South", true, "Today 11:30"),
                crew("Fiber specialists", "Main office", false, "Today 16:00"));
        return area == null ? crews : crews.stream().filter(crew -> area.equalsIgnoreCase((String) crew.get("area")))
                .toList();
    }

    private static Map<String, Object> crew(String name, String area, boolean available, String nextSlot) {
        return Map.of("name", name, "area", area, "available", available, "nextSlot", nextSlot);
    }

    private static String base(HttpServletRequest request) {
        return request.getScheme() + "://" + request.getServerName() + ":" + request.getServerPort()
                + request.getContextPath();
    }

    private static void write(HttpServletResponse response, String json) throws IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(json);
    }

    @Override
    public void close() {
        pool.shutdown();
    }

    /** The agent's one skill, as the A2A SDK runs it. */
    private final class Executor implements AgentExecutor {

        @Override
        public void execute(RequestContext context, EventQueue queue) throws JSONRPCError {
            TaskUpdater updater = new TaskUpdater(context, queue);
            if (context.getTask() == null) {
                updater.submit();
            }
            updater.startWork();
            Object skill = context.getMessage().getMetadata() == null ? null
                    : context.getMessage().getMetadata().get("skill");
            if (skill != null && !SKILL.equals(skill)) {
                updater.fail(updater.newAgentMessage(List.of(new TextPart("No skill '" + skill + "' here; ask for "
                        + SKILL + ".")), null));
                return;
            }
            String area = context.getMessage().getParts().stream().filter(DataPart.class::isInstance)
                    .map(part -> ((DataPart) part).getData().get("area")).filter(String.class::isInstance)
                    .map(String.class::cast).findFirst().orElse(null);
            updater.addArtifact(List.of(new DataPart(Map.of("crews", crews(area)))), null, "crews", null);
            updater.complete();
        }

        @Override
        public void cancel(RequestContext context, EventQueue queue) throws JSONRPCError {
            new TaskUpdater(context, queue).cancel();
        }
    }
}
