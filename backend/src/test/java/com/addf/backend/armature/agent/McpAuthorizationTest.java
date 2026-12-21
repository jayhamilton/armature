package com.addf.backend.armature.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientSseClientTransport;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.context.WebApplicationContext;

import com.addf.backend.armature.identity.SignedInClients;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The MCP server needs a token and acts as the token's person (SPEC-INC-03, 03c): a client without one is
 * told where to learn how to get one (RFC 9728), and with one, the assistant's tools see that person's
 * boards only. Over a real port, with the MCP SDK's own client, as an outside MCP client would connect.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.ai.ollama.init.pull-model-strategy=never")
class McpAuthorizationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private WebApplicationContext context;

    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void withoutATokenTheClientIsToldWhereToGetOne() throws Exception {
        HttpResponse<String> refused = http.send(HttpRequest.newBuilder(uri("/sse")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(refused.statusCode()).isEqualTo(401);
        assertThat(refused.headers().firstValue("WWW-Authenticate")).hasValue(
                "Bearer resource_metadata=\"http://localhost:" + port + "/.well-known/oauth-protected-resource\"");

        JsonNode metadata = json.readTree(http.send(HttpRequest.newBuilder(uri("/.well-known/oauth-protected-resource"))
                .build(), HttpResponse.BodyHandlers.ofString()).body());
        assertThat(metadata.get("authorization_servers").get(0).asString()).isEqualTo("http://localhost:8080");
        assertThat(metadata.get("resource_name").asString()).isEqualTo("Armature");
    }

    @Test
    void withATokenTheToolsActAsThatPerson() throws Exception {
        SignedInClients signedIn = new SignedInClients(context);
        String alice = signedIn.token(SignedInClients.ALICE);
        HttpResponse<String> created = http.send(HttpRequest.newBuilder(uri("/board"))
                .header("Authorization", "Bearer " + alice).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"title\":\"Over MCP\"}")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(created.statusCode()).isEqualTo(201);

        try (McpSyncClient client = connect(alice)) {
            assertThat(client.listTools().tools()).extracting(McpSchema.Tool::name)
                    .contains("navigate_boards", "compose_board", "search_help")
                    .doesNotContain("add_gadget", "move_gadget", "list_boards");
            assertThat(text(client.callTool(new McpSchema.CallToolRequest("navigate_boards", Map.of()))))
                    .contains("Over MCP");
            assertThat(client.listResources().resources()).extracting(McpSchema.Resource::uri)
                    .contains("help://problems/board-read-only", "help://relations/apply");
            McpSchema.TextResourceContents page = (McpSchema.TextResourceContents) client
                    .readResource(new McpSchema.ReadResourceRequest("help://problems/board-read-only")).contents().getFirst();
            assertThat(page.text()).contains("# This board cannot be changed in its current state");
        }
        try (McpSyncClient carol = connect(signedIn.token(SignedInClients.CAROL))) {
            assertThat(text(carol.callTool(new McpSchema.CallToolRequest("navigate_boards", Map.of()))))
                    .doesNotContain("Over MCP");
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
