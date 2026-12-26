package com.addf.backend.armature.a2a;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.problem.ProducesProblem;
import io.a2a.client.http.A2ACardResolver;
import io.a2a.client.http.JdkA2AHttpClient;
import io.a2a.client.transport.jsonrpc.JSONRPCTransport;
import io.a2a.client.transport.spi.interceptors.ClientCallContext;
import io.a2a.spec.AgentCard;
import io.a2a.spec.Artifact;
import io.a2a.spec.DataPart;
import io.a2a.spec.Message;
import io.a2a.spec.MessageSendParams;
import io.a2a.spec.Task;
import io.a2a.spec.TaskState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The plan's measure for INC-08 (SPEC-INC-08, 08b): "a test peer agent requests a billing board for a customer and
 * receives a usable artifact; unauthorized callers are refused." The peer here is written as another organization's
 * agent would be: it reads the agent card, gets a token of its own from the issuer's token endpoint with client
 * credentials, exchanges Bob's token for one that names both of them (RFC 8693), and calls Armature with the A2A
 * SDK's JSON-RPC client, over a real port. Only Bob's own sign in (the device flow) goes through the test's helpers.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.ai.ollama.init.pull-model-strategy=never")
class A2aPeerAgentTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String PEER = "armature-peer-demo";
    private static final String SECRET = "armature-peer-demo-dev-secret";
    private static final String TOKEN_EXCHANGE = "urn:ietf:params:oauth:grant-type:token-exchange";
    private static final String ACCESS_TOKEN = "urn:ietf:params:oauth:token-type:access_token";

    @LocalServerPort
    private int port;

    @Autowired
    private WebApplicationContext context;

    private SignedInClients signedIn;
    private final HttpClient http = HttpClient.newHttpClient();

    @BeforeEach
    void clients() {
        signedIn = new SignedInClients(context);
    }

    @Test
    void aPeerAgentGetsABillingBoardForBobsCustomerAndCanUseIt() throws Exception {
        AgentCard card = new A2ACardResolver(new JdkA2AHttpClient(), base()).getAgentCard();
        assertThat(card.securitySchemes()).containsKey("armature");

        String token = exchange(bobsToken(), "agent:compose board:edit board:read");
        Task task = (Task) transport(card).sendMessage(billingBoard(true), bearer(token));

        assertThat(task.getStatus().state()).isEqualTo(TaskState.COMPLETED);
        Map<String, Object> board = data(task, "board");
        assertThat(board.get("title")).isEqualTo("Billing for Acme Corp");
        assertThat((List<?>) board.get("gadgetInstance")).hasSize(2);

        // Usable: the board's href, with the same token, answers the board, owned by Bob.
        HttpResponse<String> read = http.send(HttpRequest.newBuilder(local((String) board.get("href")))
                .header("Authorization", "Bearer " + token).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(read.statusCode()).isEqualTo(200);
        assertThat(JSON.readTree(read.body()).at("/owner/id").asString()).isEqualTo(signedIn.userId(SignedInClients.BOB));
    }

    @Test
    void aPeerWithoutBoardEditMayProposeButNotApply() throws Exception {
        AgentCard card = new A2ACardResolver(new JdkA2AHttpClient(), base()).getAgentCard();
        String token = exchange(bobsToken(), "agent:compose");

        Task proposed = (Task) transport(card).sendMessage(billingBoard(false), bearer(token));
        Task applied = (Task) transport(card).sendMessage(billingBoard(true), bearer(token));

        assertThat(proposed.getStatus().state()).isEqualTo(TaskState.COMPLETED);
        assertThat(applied.getStatus().state()).isEqualTo(TaskState.FAILED);
        assertThat(applied.getStatus().message().getMetadata()).containsEntry("problem", "not-permitted");
    }

    @Test
    void theIssuerGrantsAPeerNoScopeItWasNotRegisteredFor() throws Exception {
        HttpResponse<String> response = token("grant_type=" + TOKEN_EXCHANGE + "&subject_token=" + bobsToken()
                + "&subject_token_type=" + ACCESS_TOKEN + "&actor_token=" + peerToken() + "&actor_token_type="
                + ACCESS_TOKEN + "&scope=" + encode("agent:compose capability:manage"));

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("invalid_scope");
    }

    @Test
    void callersThatAreNotAPeerActingForAPersonAreRefused() throws Exception {
        AgentCard card = new A2ACardResolver(new JdkA2AHttpClient(), base()).getAgentCard();
        JSONRPCTransport transport = transport(card);

        // The SDK's client reports a 401 as "Authentication failed" and a 403 as "Authorization failed".
        assertThatThrownBy(() -> transport.sendMessage(billingBoard(false), new ClientCallContext(Map.of(), Map.of())))
                .hasMessageContaining("Authentication failed");
        // The peer on its own: its client credentials token names no person (401).
        String peerOnly = peerToken();
        assertThatThrownBy(() -> transport.sendMessage(billingBoard(false), bearer(peerOnly)))
                .hasMessageContaining("Authentication failed");
        // Bob on his own: his token names no agent acting for him (403, delegation-required).
        String bobOnly = bobsToken();
        assertThatThrownBy(() -> transport.sendMessage(billingBoard(false), bearer(bobOnly)))
                .hasMessageContaining("Authorization failed");
    }

    @Test
    @ProducesProblem("delegation-required")
    void aPersonsOwnTokenIsDelegationRequired() throws Exception {
        MvcResult result = signedIn.mvc().perform(post("/a2a")
                .header("Authorization", "Bearer " + signedIn.token(SignedInClients.BOB))
                .contentType(MediaType.APPLICATION_JSON)
                .content(A2aAgentTest.send(Map.of("skill", "summarize-board", "boardId", "x")))).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(403);
        assertThat(JSON.readTree(result.getResponse().getContentAsString()).get("type").asString())
                .endsWith("/problems/delegation-required");
    }

    /** Bob signs in on a device, as a person would for the peer's app; the token is a real one from the issuer. */
    private String bobsToken() throws Exception {
        JsonNode device = json(signedIn.mvc().perform(post("/oauth2/device_authorization")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .content("client_id=armature-cli&scope=profile")).andReturn());
        signedIn.approveDevice(device.get("user_code").asString(), SignedInClients.BOB);
        return json(signedIn.mvc().perform(post("/oauth2/token").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .content("grant_type=urn:ietf:params:oauth:grant-type:device_code&client_id=armature-cli&device_code="
                        + device.get("device_code").asString())).andReturn()).get("access_token").asString();
    }

    /** The peer's own token: client credentials. */
    private String peerToken() throws Exception {
        HttpResponse<String> response = token("grant_type=client_credentials");
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return JSON.readTree(response.body()).get("access_token").asString();
    }

    /** Bob's token, exchanged with the peer's own as the actor token, for one that names both and these scopes. */
    private String exchange(String subjectToken, String scopes) throws Exception {
        HttpResponse<String> response = token("grant_type=" + TOKEN_EXCHANGE + "&subject_token=" + subjectToken
                + "&subject_token_type=" + ACCESS_TOKEN + "&actor_token=" + peerToken() + "&actor_token_type="
                + ACCESS_TOKEN + "&scope=" + encode(scopes));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return JSON.readTree(response.body()).get("access_token").asString();
    }

    private HttpResponse<String> token(String form) throws Exception {
        String basic = Base64.getEncoder().encodeToString((PEER + ":" + SECRET).getBytes(StandardCharsets.UTF_8));
        return http.send(HttpRequest.newBuilder(URI.create(base() + "/oauth2/token"))
                .header("Authorization", "Basic " + basic)
                .header("Content-Type", MediaType.APPLICATION_FORM_URLENCODED_VALUE)
                .POST(HttpRequest.BodyPublishers.ofString(form)).build(), HttpResponse.BodyHandlers.ofString());
    }

    /** The card names the address peers reach Armature at; in a test that is this port. */
    private JSONRPCTransport transport(AgentCard card) {
        return new JSONRPCTransport(new JdkA2AHttpClient(), card, base() + "/a2a", List.of());
    }

    private static ClientCallContext bearer(String token) {
        return new ClientCallContext(Map.of(), Map.of("Authorization", "Bearer " + token));
    }

    private static MessageSendParams billingBoard(boolean apply) {
        Map<String, Object> request = Map.of("skill", "compose-board", "title", "Billing for Acme Corp",
                "description", "Acme Corp's bill this month", "apply", apply,
                "rows", List.of(Map.of("layout", "two_col_equal", "gadgets", List.of(
                        Map.of("type", "BarChartComponent", "title", "Charges by service", "column", 0),
                        Map.of("type", "NumberCardComponent", "title", "Balance due", "column", 1)))));
        return new MessageSendParams.Builder().message(new Message.Builder().role(Message.Role.USER)
                .messageId(UUID.randomUUID().toString()).parts(new DataPart(request)).build()).build();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> data(Task task, String name) {
        Artifact artifact = task.getArtifacts().stream().filter(found -> name.equals(found.name())).findFirst()
                .orElseThrow();
        return ((DataPart) artifact.parts().stream().filter(DataPart.class::isInstance).findFirst().orElseThrow())
                .getData();
    }

    private String base() {
        return "http://localhost:" + port;
    }

    /** An absolute link from an artifact, on this test's port. */
    private URI local(String href) {
        URI link = URI.create(href);
        return URI.create(base() + link.getRawPath());
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static JsonNode json(MvcResult result) throws Exception {
        assertThat(result.getResponse().getStatus()).as(result.getResponse().getContentAsString()).isEqualTo(200);
        return JSON.readTree(result.getResponse().getContentAsString());
    }
}
