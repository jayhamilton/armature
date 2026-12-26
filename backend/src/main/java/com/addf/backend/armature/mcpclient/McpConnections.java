package com.addf.backend.armature.mcpclient;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import com.addf.backend.armature.datasource.EndpointClient;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Armature's connections to MCP servers (SPEC-INC-07, 07a): one MCP Java SDK client per address, over streamable
 * HTTP, initialized on first use and kept until a call fails, when it is closed so the next call starts afresh.
 * Every address passes {@link EndpointClient#allowed} first, so an MCP server is reached only where a REST endpoint
 * could be, and redirects are not followed.
 *
 * <h2>Pattern</h2>
 * Adapter: it adapts the MCP SDK's client to records of Armature's own ({@link McpTool}, {@link McpToolResult},
 * {@link McpResource}), so the SDK stays inside this module.
 *
 * <h2>Principle</h2>
 * Dependency inversion is not needed here (one implementation, ADR-0010's rule on ports), so callers use this
 * class directly; the records keep them free of the SDK.
 *
 * <h2>Why here</h2>
 * Discovery, activation checks, data sources, the assistant's tools, and app gadgets all talk to the same servers;
 * one place keeps one connection per server and one way of turning a failure into {@code mcp-server-unavailable}.
 *
 * <h2>How to extend</h2>
 * Add a method per MCP request a caller needs, answering a record of this module. Credentials for servers that
 * need them belong here when they arrive, beside the allow list.
 *
 * <h2>See also</h2>
 * {@code docs/help/problems/mcp-server-unavailable.md}, {@code McpDiscovery}.
 */
@Component
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class McpConnections implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(McpConnections.class);
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);
    private static final int MAX_TOOL_PAGES = 20;

    private final EndpointClient addresses;
    private final JsonMapper json;
    private final Map<URI, McpSyncClient> clients = new ConcurrentHashMap<>();
    private volatile boolean running;

    public McpConnections(EndpointClient addresses, JsonMapper json) {
        this.addresses = addresses;
        this.json = json;
    }

    /** What the server says about itself; also proves it answers MCP. */
    public McpServerInfo describe(String address) {
        return use(address, client -> {
            McpSchema.InitializeResult result = client.getCurrentInitializationResult();
            McpSchema.Implementation info = result == null ? client.getServerInfo() : result.serverInfo();
            return new McpServerInfo(info == null ? null : info.name(), info == null ? null : info.title(),
                    info == null ? null : info.version(), result == null ? null : result.instructions());
        });
    }

    /** Every tool the server lists, following its pages. */
    public List<McpTool> tools(String address) {
        return use(address, client -> {
            List<McpTool> tools = new ArrayList<>();
            String cursor = null;
            for (int page = 0; page < MAX_TOOL_PAGES; page++) {
                McpSchema.ListToolsResult result = cursor == null ? client.listTools() : client.listTools(cursor);
                for (McpSchema.Tool tool : result.tools()) {
                    boolean readOnly = tool.annotations() != null && Boolean.TRUE.equals(tool.annotations().readOnlyHint());
                    tools.add(new McpTool(tool.name(), tool.title() != null ? tool.title()
                            : tool.annotations() == null ? null : tool.annotations().title(), tool.description(),
                            tool.inputSchema() == null ? json.createObjectNode() : json.valueToTree(tool.inputSchema()),
                            readOnly, McpTool.appResource(tool.meta())));
                }
                cursor = result.nextCursor();
                if (cursor == null || cursor.isBlank()) {
                    break;
                }
            }
            return tools;
        });
    }

    /** Calls a tool and answers what it returned, an {@code isError} result included. */
    public McpToolResult call(String address, String tool, Map<String, Object> arguments) {
        return use(address, client -> {
            McpSchema.CallToolResult result = client.callTool(new McpSchema.CallToolRequest(tool,
                    arguments == null ? Map.of() : arguments));
            List<String> texts = new ArrayList<>();
            if (result.content() != null) {
                for (McpSchema.Content content : result.content()) {
                    if (content instanceof McpSchema.TextContent text) {
                        texts.add(text.text());
                    }
                }
            }
            JsonNode structured = result.structuredContent() == null ? null : json.valueToTree(result.structuredContent());
            return new McpToolResult(Boolean.TRUE.equals(result.isError()), structured, texts,
                    sdkJson(result.content() == null ? List.of() : result.content()));
        });
    }

    /** Reads a resource's first text content. */
    public McpResource read(String address, String uri) {
        return use(address, client -> {
            McpSchema.ReadResourceResult result = client.readResource(new McpSchema.ReadResourceRequest(uri));
            for (McpSchema.ResourceContents contents : result.contents()) {
                if (contents instanceof McpSchema.TextResourceContents text) {
                    JsonNode meta = text.meta() == null ? json.createObjectNode() : json.valueToTree(text.meta());
                    return new McpResource(text.uri(), text.mimeType(), text.text(), meta);
                }
            }
            throw new McpServerUnavailableException("The MCP server at '" + address + "' has no text for the resource '"
                    + uri + "'.");
        });
    }

    @Override
    public void start() {
        running = true;
    }

    /**
     * Closes every connection as the application stops, before the web server's graceful shutdown (the default
     * phase stops first), so an open stream to a server in this same application does not hold the shutdown up.
     */
    @Override
    public void stop() {
        running = false;
        clients.values().forEach(McpConnections::closeQuietly);
        clients.clear();
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    private <T> T use(String address, Function<McpSyncClient, T> call) {
        URI uri = addresses.allowed(address);
        McpSyncClient client;
        try {
            client = clients.computeIfAbsent(uri, this::open);
        } catch (RuntimeException failed) {
            throw unavailable(address, failed);
        }
        try {
            return call.apply(client);
        } catch (McpServerUnavailableException failed) {
            throw failed;
        } catch (RuntimeException failed) {
            // A broken session or a server that restarted: start afresh next time.
            if (clients.remove(uri, client)) {
                closeQuietly(client);
            }
            throw unavailable(address, failed);
        }
    }

    private McpSyncClient open(URI uri) {
        String base = uri.getScheme() + "://" + uri.getAuthority();
        String endpoint = uri.getRawPath() + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
        HttpClientStreamableHttpTransport transport = HttpClientStreamableHttpTransport.builder(base)
                .endpoint(endpoint.isEmpty() ? "/" : endpoint)
                .clientBuilder(HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER))
                .connectTimeout(CONNECT_TIMEOUT)
                .openConnectionOnStartup(false)
                .build();
        McpSyncClient client = McpClient.sync(transport)
                .clientInfo(new McpSchema.Implementation("armature", "Armature", "1.0.0"))
                .requestTimeout(REQUEST_TIMEOUT)
                .initializationTimeout(REQUEST_TIMEOUT)
                .build();
        try {
            client.initialize();
        } catch (RuntimeException failed) {
            closeQuietly(client);
            throw failed;
        }
        log.info("Connected to the MCP server at {}", uri);
        return client;
    }

    private JsonNode sdkJson(Object value) {
        try {
            return json.readTree(McpJsonDefaults.getMapper().writeValueAsString(value));
        } catch (IOException | RuntimeException unreadable) {
            return json.createArrayNode();
        }
    }

    private static McpServerUnavailableException unavailable(String address, RuntimeException cause) {
        String why = cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
        if (why.length() > 300) {
            why = why.substring(0, 300) + "...";
        }
        return new McpServerUnavailableException("The MCP server at '" + address + "' did not answer: " + why);
    }

    private static void closeQuietly(McpSyncClient client) {
        try {
            client.close();
        } catch (RuntimeException ignored) {
            // Closing a broken client can fail too; it is being dropped either way.
        }
    }
}
