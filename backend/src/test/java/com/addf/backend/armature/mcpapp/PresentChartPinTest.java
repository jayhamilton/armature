package com.addf.backend.armature.mcpapp;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.identity.SignedInClients;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientSseClientTransport;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The {@code present_chart} dashboard path (SPEC-INC-05, 05d): when the person answers the elicitation
 * with a dashboard gadget, the chart is pinned to their board as an answer, and the result says where.
 * Over a real port, with the MCP SDK's own client answering the elicitation, as an outside MCP host would.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.ai.ollama.init.pull-model-strategy=never")
class PresentChartPinTest {

    private static final Map<String, Object> CHART = Map.of("chartType", "bar", "title", "Tickets by team",
            "labels", List.of("Hosting", "Traffic"), "series", List.of(Map.of("name", "Open", "values", List.of(4, 9))));

    @LocalServerPort
    private int port;

    @Autowired
    private WebApplicationContext context;

    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void aChartForTheDashboardIsPinnedToThePersonsBoard() throws Exception {
        String token = new SignedInClients(context).token(SignedInClients.DAVE);
        McpSchema.CallToolResult result;
        try (McpSyncClient client = connect(token, "DASHBOARD_GADGET")) {
            result = client.callTool(new McpSchema.CallToolRequest("present_chart", CHART));
        }
        JsonNode content = json.valueToTree(result.structuredContent());
        assertThat(content.get("presentation").asString()).isEqualTo("dashboard_gadget");
        assertThat(content.at("/pinnedAnswer/board/title").asString()).isEqualTo("Pinned answers");
        assertThat(((McpSchema.TextContent) result.content().getFirst()).text())
                .contains("pinned to the board \"Pinned answers\"");

        JsonNode pinned = get(content.at("/pinnedAnswer/href").asString(), token);
        assertThat(pinned.get("state").asString()).isEqualTo("FRESH");
        assertThat(pinned.get("question").asString()).isEqualTo("Tickets by team");
        assertThat(pinned.get("value").toString()).isEqualTo("[{\"name\":\"Hosting\",\"value\":4.0},{\"name\":\"Traffic\",\"value\":9.0}]");
        JsonNode gadget = get(pinned.at("/gadgetInstance/href").asString(), token);
        assertThat(gadget.get("@type").asString()).isEqualTo("BarChartComponent");
        assertThat(gadget.get("title").asString()).isEqualTo("Tickets by team");
    }

    @Test
    void aChartForTheConversationIsNotPinned() {
        String token = new SignedInClients(context).token(SignedInClients.DAVE);
        try (McpSyncClient client = connect(token, "CHAT_RESPONSE")) {
            McpSchema.CallToolResult result = client.callTool(new McpSchema.CallToolRequest("present_chart", CHART));
            JsonNode content = json.valueToTree(result.structuredContent());
            assertThat(content.get("presentation").asString()).isEqualTo("chat_response");
            assertThat(content.has("pinnedAnswer")).isFalse();
        }
    }

    @Test
    void anAreaChartKeepsEverySeries() {
        List<Map<String, Object>> rows = ChartsApp.rows("area", List.of("Mon", "Tue"), List.of(
                new ChartSeries("Hosting", List.of(1.0, 2.0)), new ChartSeries("Traffic", List.of(3.0, 4.0))));
        assertThat(json.valueToTree(rows).toString()).isEqualTo("[{\"name\":\"Hosting\",\"series\":[{\"name\":\"Mon\","
                + "\"value\":1.0},{\"name\":\"Tue\",\"value\":2.0}]},{\"name\":\"Traffic\",\"series\":[{\"name\":\"Mon\","
                + "\"value\":3.0},{\"name\":\"Tue\",\"value\":4.0}]}]");
    }

    private McpSyncClient connect(String token, String presentation) {
        McpSyncClient client = McpClient.sync(HttpClientSseClientTransport.builder("http://localhost:" + port)
                        .httpRequestCustomizer((request, method, endpoint, body, transport) ->
                                request.header("Authorization", "Bearer " + token))
                        .build())
                .capabilities(McpSchema.ClientCapabilities.builder().elicitation().build())
                .elicitation(request -> new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.ACCEPT,
                        Map.of("presentation", presentation)))
                .requestTimeout(Duration.ofSeconds(20)).build();
        client.initialize();
        return client;
    }

    private JsonNode get(String path, String token) throws Exception {
        HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Authorization", "Bearer " + token).header("Accept", "application/json").build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return json.readTree(response.body());
    }
}
