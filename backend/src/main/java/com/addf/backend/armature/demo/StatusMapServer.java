package com.addf.backend.armature.demo;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.HttpServletStreamableServerTransportProvider;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.servlet.http.HttpServlet;

/**
 * <em>Status map</em>, the demo's third party MCP server (SPEC-INC-07, 07a, decision 5): a service that knows nothing
 * of Armature, written only with the MCP Java SDK, as any team could write one. It runs inside the demo backend at
 * {@value #PATH}, as the demo's REST services run under {@code /demo}, so the demo stays one command.
 *
 * <p>It offers three tools: {@code list_incidents} (read only, structured output), {@code show_status_map} (read only,
 * an MCP App whose view is {@code ui://status-map/map.html}), and {@code report_incident} (changes things). Its incidents
 * follow the demo scenario: the store's slowdown is open while the scenario is at {@code SLOWDOWN}, and
 * reported incidents are added to it until the application stops.
 *
 * <p>Nothing here uses Armature's own types, not even the demo scenario: it is told whether the site is slow, as a
 * real service would know from its own checks. If this class needed an Armature type, the claim that a third party
 * server needs no Armature code would no longer be true.
 */
public final class StatusMapServer implements AutoCloseable {

    /** Where the server answers MCP over streamable HTTP. */
    public static final String PATH = "/demo/mcp/status-map";

    /** The view of {@code show_status_map}. */
    public static final String MAP_RESOURCE = "ui://status-map/map.html";

    private static final String APP_MIME_TYPE = "text/html;profile=mcp-app";

    private final BooleanSupplier siteSlow;
    private final List<Map<String, Object>> reported = new CopyOnWriteArrayList<>();
    private final HttpServletStreamableServerTransportProvider transport;
    private final McpSyncServer server;

    /** @param siteSlow whether the online store is slow now */
    public StatusMapServer(BooleanSupplier siteSlow) {
        this.siteSlow = siteSlow;
        this.transport = HttpServletStreamableServerTransportProvider.builder().mcpEndpoint(PATH).build();
        this.server = McpServer.sync(transport)
                .serverInfo(new McpSchema.Implementation("status-map", "Status map", "1.0.0"))
                .instructions("Open incidents by area, on a map.")
                .capabilities(McpSchema.ServerCapabilities.builder().tools(true).resources(false, false).build())
                .tools(listIncidents(), showStatusMap(), reportIncident())
                .resources(mapView())
                .build();
    }

    /** The servlet to register at {@link #PATH}. */
    public HttpServlet servlet() {
        return transport;
    }

    @Override
    public void close() {
        server.closeGracefully();
    }

    /** The open incidents now: the scenario's slowdown while it lasts, then any reported ones. */
    List<Map<String, Object>> incidents() {
        List<Map<String, Object>> incidents = new ArrayList<>();
        if (siteSlow.getAsBoolean()) {
            incidents.add(incident("inc-1", "East", "More visitors than the servers can serve", "2026-12-08T09:12:00Z", 70, 48));
        }
        incidents.addAll(reported);
        return incidents;
    }

    private McpServerFeatures.SyncToolSpecification listIncidents() {
        McpSchema.Tool tool = McpSchema.Tool.builder()
                .name("list_incidents")
                .title("Open incidents")
                .description("Lists the incidents that are open now, with their area and cause.")
                .inputSchema(McpJsonDefaults.getMapper(), "{\"type\":\"object\",\"properties\":{}}")
                .outputSchema(McpJsonDefaults.getMapper(), OUTPUT_SCHEMA)
                .annotations(new McpSchema.ToolAnnotations("Open incidents", true, false, true, false, null))
                .build();
        return McpServerFeatures.SyncToolSpecification.builder().tool(tool)
                .callHandler((exchange, request) -> result()).build();
    }

    private McpServerFeatures.SyncToolSpecification showStatusMap() {
        McpSchema.Tool tool = McpSchema.Tool.builder()
                .name("show_status_map")
                .title("Status map")
                .description("Shows the open incidents on a map of the service areas.")
                .inputSchema(McpJsonDefaults.getMapper(), "{\"type\":\"object\",\"properties\":{}}")
                .outputSchema(McpJsonDefaults.getMapper(), OUTPUT_SCHEMA)
                .annotations(new McpSchema.ToolAnnotations("Status map", true, false, true, false, null))
                .meta(Map.of("ui", Map.of("resourceUri", MAP_RESOURCE)))
                .build();
        return McpServerFeatures.SyncToolSpecification.builder().tool(tool)
                .callHandler((exchange, request) -> result()).build();
    }

    private McpServerFeatures.SyncToolSpecification reportIncident() {
        McpSchema.Tool tool = McpSchema.Tool.builder()
                .name("report_incident")
                .title("Report an incident")
                .description("Reports a new incident in an area.")
                .inputSchema(McpJsonDefaults.getMapper(), """
                        {"type":"object","properties":{"area":{"type":"string"},"cause":{"type":"string"}},
                         "required":["area"]}""")
                .annotations(new McpSchema.ToolAnnotations("Report an incident", false, false, false, false, null))
                .build();
        return McpServerFeatures.SyncToolSpecification.builder().tool(tool).callHandler((exchange, request) -> {
            Map<String, Object> arguments = request.arguments() == null ? Map.of() : request.arguments();
            Object area = arguments.get("area");
            if (!(area instanceof String named) || named.isBlank()) {
                return McpSchema.CallToolResult.builder().isError(true)
                        .addTextContent("Say which area the incident is in.").build();
            }
            Object cause = arguments.get("cause");
            Map<String, Object> incident = incident("rep-" + (reported.size() + 1), named,
                    cause instanceof String text && !text.isBlank() ? text : "Reported by a customer",
                    "2026-12-25T12:00:00Z", 20 + (reported.size() * 17) % 60, 25 + (reported.size() * 23) % 50);
            reported.add(incident);
            return McpSchema.CallToolResult.builder().addTextContent("Reported an incident in " + named + ".")
                    .structuredContent(Map.of("incident", incident)).build();
        }).build();
    }

    private McpServerFeatures.SyncResourceSpecification mapView() {
        McpSchema.Resource resource = McpSchema.Resource.builder()
                .uri(MAP_RESOURCE)
                .name("status-map")
                .title("Status map")
                .mimeType(APP_MIME_TYPE)
                .build();
        String html = read("demo/status-map.html");
        return new McpServerFeatures.SyncResourceSpecification(resource, (exchange, request) ->
                new McpSchema.ReadResourceResult(List.of(new McpSchema.TextResourceContents(MAP_RESOURCE, APP_MIME_TYPE,
                        html, Map.of("ui", Map.of("csp", Map.of("connectDomains", List.of(),
                                "resourceDomains", List.of())))))));
    }

    private McpSchema.CallToolResult result() {
        List<Map<String, Object>> incidents = incidents();
        String summary = incidents.isEmpty() ? "No incidents are open." : incidents.size() == 1 ? "1 incident is open."
                : incidents.size() + " incidents are open.";
        return McpSchema.CallToolResult.builder().addTextContent(summary)
                .structuredContent(Map.of("incidents", incidents, "summary", summary)).build();
    }

    private static Map<String, Object> incident(String id, String area, String cause, String since, int x, int y) {
        Map<String, Object> incident = new LinkedHashMap<>();
        incident.put("id", id);
        incident.put("area", area);
        incident.put("cause", cause);
        incident.put("status", "open");
        incident.put("since", since);
        incident.put("x", x);
        incident.put("y", y);
        return incident;
    }

    private static String read(String path) {
        try (InputStream in = StatusMapServer.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("The status map view is missing from the classpath: " + path);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }

    private static final String OUTPUT_SCHEMA = """
            {"type":"object","properties":{
              "summary":{"type":"string"},
              "incidents":{"type":"array","items":{"type":"object","properties":{
                "id":{"type":"string"},"area":{"type":"string"},"cause":{"type":"string"},
                "status":{"type":"string"},"since":{"type":"string"},
                "x":{"type":"number"},"y":{"type":"number"}}}}},
             "required":["incidents"]}""";
}
