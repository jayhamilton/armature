package com.addf.backend.armature.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

import com.addf.backend.armature.identity.SignedInClients;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientSseClientTransport;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The penetration test of the MCP server (SPEC-INC-10, 10c), over a real port with the MCP SDK's own client as an
 * outside MCP client would connect, and with raw HTTP where an attacker would not use a well behaved client.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.ai.ollama.init.pull-model-strategy=never")
class McpPenetrationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @LocalServerPort
    private int port;

    @Autowired
    private WebApplicationContext context;

    private final HttpClient http = HttpClient.newHttpClient();
    private SignedInClients signedIn;

    @BeforeEach
    void clients() {
        signedIn = new SignedInClients(context);
    }

    @Test
    void anotherOrganizationsBoardIsNotReachedByFollowingItsHref() throws Exception {
        String alice = signedIn.token(SignedInClients.ALICE);
        JsonNode board = JSON.readTree(http.send(HttpRequest.newBuilder(uri("/board"))
                .header("Authorization", "Bearer " + alice).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"title\":\"Acme MCP secret\"}")).build(),
                HttpResponse.BodyHandlers.ofString()).body());
        String href = board.get("href").asString();
        try (McpSyncClient carol = connect(signedIn.token(SignedInClients.CAROL))) {
            String answer = text(carol.callTool(new McpSchema.CallToolRequest("navigate_boards", Map.of("href", href))));
            assertThat(answer).doesNotContain("Acme MCP secret");
            String proposal = text(carol.callTool(new McpSchema.CallToolRequest("compose_board", Map.of(
                    "boardId", board.get("id").asString(), "title", "Taken", "rows", java.util.List.of()))));
            assertThat(proposal).doesNotContain("Acme MCP secret");
        }
    }

    @Test
    void aSessionIsReachedOnlyWithATokenAndItsUnguessableId() throws Exception {
        String alice = signedIn.token(SignedInClients.ALICE);
        HttpResponse<InputStream> stream = http.send(HttpRequest.newBuilder(uri("/sse"))
                .header("Authorization", "Bearer " + alice).header("Accept", "text/event-stream").build(),
                HttpResponse.BodyHandlers.ofInputStream());
        try (BufferedReader events = new BufferedReader(new InputStreamReader(stream.body(), StandardCharsets.UTF_8))) {
            String endpoint = null;
            for (String line = events.readLine(); line != null && endpoint == null; line = events.readLine()) {
                if (line.startsWith("data:")) {
                    endpoint = line.substring(5).strip();
                }
            }
            assertThat(endpoint).contains("sessionId=");
            String call = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\",\"params\":{}}";
            HttpResponse<String> anonymous = http.send(HttpRequest.newBuilder(uri(endpoint))
                    .header("Content-Type", "application/json").timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString(call)).build(), HttpResponse.BodyHandlers.ofString());
            assertThat(anonymous.statusCode()).as("nobody posting into Alice's session").isEqualTo(401);
            HttpResponse<String> guessed = http.send(HttpRequest.newBuilder(uri("/mcp/message?sessionId="
                    + java.util.UUID.randomUUID())).header("Authorization", "Bearer " + signedIn.token(
                            SignedInClients.CAROL)).header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(10)).POST(HttpRequest.BodyPublishers.ofString(call)).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(guessed.statusCode()).as("a session id that was never issued").isEqualTo(404);
        } finally {
            stream.body().close();
        }
    }

    private McpSyncClient connect(String token) {
        McpSyncClient client = McpClient.sync(HttpClientSseClientTransport.builder("http://localhost:" + port)
                        .httpRequestCustomizer((request, method, endpoint, body, transport) ->
                                request.header("Authorization", "Bearer " + token))
                        .build())
                .requestTimeout(Duration.ofSeconds(20)).build();
        client.initialize();
        return client;
    }

    private static String text(McpSchema.CallToolResult result) {
        return ((McpSchema.TextContent) result.content().getFirst()).text();
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
