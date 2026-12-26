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
 * <em>Outage map</em>, the demo's third party MCP server (SPEC-INC-07, 07a, decision 5): a service that knows nothing
 * of Armature, written only with the MCP Java SDK, as any team could write one. It runs inside the demo backend at
 * {@value #PATH}, as the demo's REST services run under {@code /demo}, so the demo stays one command.
 *
 * <p>It offers three tools: {@code list_outages} (read only, structured output), {@code show_outage_map} (read only,
 * an MCP App whose view is {@code ui://outage-map/map.html}), and {@code report_outage} (changes things). Its outages
 * follow the demo scenario: the fiber cut near the main office is open while the scenario is at {@code OUTAGE}, and
 * reported outages are added to it until the application stops.
 *
 * <p>Nothing here uses Armature's own types, not even the demo scenario: it is told whether the fiber is down, as a
 * real service would know from its own network. If this class needed an Armature type, the claim that a third party
 * server needs no Armature code would no longer be true.
 */
public final class OutageMapServer implements AutoCloseable {

    /** Where the server answers MCP over streamable HTTP. */
    public static final String PATH = "/demo/mcp/outage-map";

    /** The view of {@code show_outage_map}. */
    public static final String MAP_RESOURCE = "ui://outage-map/map.html";

    private static final String APP_MIME_TYPE = "text/html;profile=mcp-app";

    private final BooleanSupplier fiberDown;
    private final List<Map<String, Object>> reported = new CopyOnWriteArrayList<>();
    private final HttpServletStreamableServerTransportProvider transport;
    private final McpSyncServer server;

    /** @param fiberDown whether the fiber near the main office is cut now */
    public OutageMapServer(BooleanSupplier fiberDown) {
        this.fiberDown = fiberDown;
        this.transport = HttpServletStreamableServerTransportProvider.builder().mcpEndpoint(PATH).build();
        this.server = McpServer.sync(transport)
                .serverInfo(new McpSchema.Implementation("outage-map", "Outage map", "1.0.0"))
                .instructions("Open network outages by area, on a map.")
                .capabilities(McpSchema.ServerCapabilities.builder().tools(true).resources(false, false).build())
                .tools(listOutages(), showOutageMap(), reportOutage())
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

    /** The open outages now: the scenario's fiber cut while it lasts, then any reported ones. */
    List<Map<String, Object>> outages() {
        List<Map<String, Object>> outages = new ArrayList<>();
        if (fiberDown.getAsBoolean()) {
            outages.add(outage("out-1", "Main office", "Fiber cut near the main office", "2026-12-08T09:12:00Z", 38, 52));
        }
        outages.addAll(reported);
        return outages;
    }

    private McpServerFeatures.SyncToolSpecification listOutages() {
        McpSchema.Tool tool = McpSchema.Tool.builder()
                .name("list_outages")
                .title("Open outages")
                .description("Lists the network outages that are open now, with their area and cause.")
                .inputSchema(McpJsonDefaults.getMapper(), "{\"type\":\"object\",\"properties\":{}}")
                .outputSchema(McpJsonDefaults.getMapper(), OUTPUT_SCHEMA)
                .annotations(new McpSchema.ToolAnnotations("Open outages", true, false, true, false, null))
                .build();
        return McpServerFeatures.SyncToolSpecification.builder().tool(tool)
                .callHandler((exchange, request) -> result()).build();
    }

    private McpServerFeatures.SyncToolSpecification showOutageMap() {
        McpSchema.Tool tool = McpSchema.Tool.builder()
                .name("show_outage_map")
                .title("Outage map")
                .description("Shows the open outages on a map of the service area.")
                .inputSchema(McpJsonDefaults.getMapper(), "{\"type\":\"object\",\"properties\":{}}")
                .outputSchema(McpJsonDefaults.getMapper(), OUTPUT_SCHEMA)
                .annotations(new McpSchema.ToolAnnotations("Outage map", true, false, true, false, null))
                .meta(Map.of("ui", Map.of("resourceUri", MAP_RESOURCE)))
                .build();
        return McpServerFeatures.SyncToolSpecification.builder().tool(tool)
                .callHandler((exchange, request) -> result()).build();
    }

    private McpServerFeatures.SyncToolSpecification reportOutage() {
        McpSchema.Tool tool = McpSchema.Tool.builder()
                .name("report_outage")
                .title("Report an outage")
                .description("Reports a new outage in an area.")
                .inputSchema(McpJsonDefaults.getMapper(), """
                        {"type":"object","properties":{"area":{"type":"string"},"cause":{"type":"string"}},
                         "required":["area"]}""")
                .annotations(new McpSchema.ToolAnnotations("Report an outage", false, false, false, false, null))
                .build();
        return McpServerFeatures.SyncToolSpecification.builder().tool(tool).callHandler((exchange, request) -> {
            Map<String, Object> arguments = request.arguments() == null ? Map.of() : request.arguments();
            Object area = arguments.get("area");
            if (!(area instanceof String named) || named.isBlank()) {
                return McpSchema.CallToolResult.builder().isError(true)
                        .addTextContent("Say which area the outage is in.").build();
            }
            Object cause = arguments.get("cause");
            Map<String, Object> outage = outage("rep-" + (reported.size() + 1), named,
                    cause instanceof String text && !text.isBlank() ? text : "Reported by a customer",
                    "2026-12-25T12:00:00Z", 20 + (reported.size() * 17) % 60, 25 + (reported.size() * 23) % 50);
            reported.add(outage);
            return McpSchema.CallToolResult.builder().addTextContent("Reported an outage in " + named + ".")
                    .structuredContent(Map.of("outage", outage)).build();
        }).build();
    }

    private McpServerFeatures.SyncResourceSpecification mapView() {
        McpSchema.Resource resource = McpSchema.Resource.builder()
                .uri(MAP_RESOURCE)
                .name("outage-map")
                .title("Outage map")
                .mimeType(APP_MIME_TYPE)
                .build();
        String html = read("demo/outage-map.html");
        return new McpServerFeatures.SyncResourceSpecification(resource, (exchange, request) ->
                new McpSchema.ReadResourceResult(List.of(new McpSchema.TextResourceContents(MAP_RESOURCE, APP_MIME_TYPE,
                        html, Map.of("ui", Map.of("csp", Map.of("connectDomains", List.of(),
                                "resourceDomains", List.of())))))));
    }

    private McpSchema.CallToolResult result() {
        List<Map<String, Object>> outages = outages();
        String summary = outages.isEmpty() ? "No outages are open." : outages.size() == 1 ? "1 outage is open."
                : outages.size() + " outages are open.";
        return McpSchema.CallToolResult.builder().addTextContent(summary)
                .structuredContent(Map.of("outages", outages, "summary", summary)).build();
    }

    private static Map<String, Object> outage(String id, String area, String cause, String since, int x, int y) {
        Map<String, Object> outage = new LinkedHashMap<>();
        outage.put("id", id);
        outage.put("area", area);
        outage.put("cause", cause);
        outage.put("status", "open");
        outage.put("since", since);
        outage.put("x", x);
        outage.put("y", y);
        return outage;
    }

    private static String read(String path) {
        try (InputStream in = OutageMapServer.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("The outage map view is missing from the classpath: " + path);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }

    private static final String OUTPUT_SCHEMA = """
            {"type":"object","properties":{
              "summary":{"type":"string"},
              "outages":{"type":"array","items":{"type":"object","properties":{
                "id":{"type":"string"},"area":{"type":"string"},"cause":{"type":"string"},
                "status":{"type":"string"},"since":{"type":"string"},
                "x":{"type":"number"},"y":{"type":"number"}}}}},
             "required":["outages"]}""";
}
