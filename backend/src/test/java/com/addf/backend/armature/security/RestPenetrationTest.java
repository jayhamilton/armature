package com.addf.backend.armature.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import com.addf.backend.armature.identity.SignedInClients;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.jwk.JWKSet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The penetration test of the REST API (SPEC-INC-10, 10c): requests an attacker would send, over a real port, to
 * Armature running in this test only. Each test names the attack; {@code docs/security/penetration-test.md} lists
 * every case with its outcome, including those other test classes already cover.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.ai.ollama.init.pull-model-strategy=never")
class RestPenetrationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** Every resource that holds an organization's or a person's data, read with nobody signed in. */
    private static final List<String> PROTECTED = List.of("/board", "/boardComposition", "/gadgetInstance/x",
            "/roleAssignment", "/user", "/role", "/hub", "/notification", "/notificationPreference/me", "/digest",
            "/pinnedAnswer", "/auditEvent", "/capability", "/eventStream?board=x", "/answer/x", "/appearance/me");

    @LocalServerPort
    private int port;

    @Autowired
    private WebApplicationContext context;

    private final HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
    private SignedInClients signedIn;

    @BeforeEach
    void clients() {
        signedIn = new SignedInClients(context);
    }

    @Test
    void nobodySignedInReadsNoProtectedResource() throws Exception {
        for (String path : PROTECTED) {
            HttpResponse<String> answer = send("GET", path, null, null);
            assertThat(answer.statusCode()).as(path).isEqualTo(401);
            assertThat(answer.headers().firstValue("Content-Type")).as(path).hasValueSatisfying(
                    type -> assertThat(type).startsWith("application/problem+json"));
            assertThat(answer.headers().firstValue("WWW-Authenticate")).as(path).isPresent();
        }
        assertThat(send("POST", "/a2a", null, "{}").statusCode()).isEqualTo(401);
        assertThat(send("POST", "/capability", null, "{}").statusCode()).isEqualTo(401);
        assertThat(send("POST", "/api/endpoints", null, "{\"name\":\"x\",\"address\":\"http://x.example\"}")
                .statusCode()).as("platform endpoints, which were open before INC-10c").isEqualTo(401);
        assertThat(send("GET", "/api/endpoints", null, null).statusCode())
                .as("their addresses, which were open to read before INC-14a").isEqualTo(401);
    }

    @Test
    void aChangeRidingOnTheSessionCookieNeedsTheCsrfToken() throws Exception {
        MockHttpSession session = new MockHttpSession();
        for (String path : List.of("/board", "/hub", "/digest", "/pinnedAnswer/x/refresh", "/capability",
                "/api/endpoints", "/answer/x/pin")) {
            int status = signedIn.mvc().perform(post(path).session(session)
                    .with(user(signedIn.userId(SignedInClients.ALICE))).contentType("application/json").content("{}"))
                    .andReturn().getResponse().getStatus();
            assertThat(status).as(path).isEqualTo(403);
        }
        int preference = signedIn.mvc().perform(put("/notificationPreference/me").session(session)
                .with(user(signedIn.userId(SignedInClients.ALICE))).contentType("application/json").content("{}"))
                .andReturn().getResponse().getStatus();
        assertThat(preference).isEqualTo(403);
    }

    @Test
    void aForgedExpiredOrMisdirectedTokenIsRefused() throws Exception {
        String alice = signedIn.userId(SignedInClients.ALICE);
        String issuer = "http://localhost:8080";
        String unsigned = base64("{\"alg\":\"none\"}") + "." + base64("{\"sub\":\"" + alice + "\",\"iss\":\"" + issuer
                + "\",\"aud\":[\"armature\"],\"exp\":" + Instant.now().plusSeconds(300).getEpochSecond() + "}") + ".";
        List<String> tokens = List.of(unsigned,
                token(otherKey(), alice, issuer, "armature", Instant.now().plusSeconds(300)),
                token(null, alice, issuer, "armature", Instant.now().minusSeconds(60)),
                token(null, alice, issuer, "someone-else", Instant.now().plusSeconds(300)),
                token(null, alice, "https://evil.example", "armature", Instant.now().plusSeconds(300)));
        for (String token : tokens) {
            assertThat(send("GET", "/board", token, null).statusCode()).isEqualTo(401);
        }
        assertThat(send("GET", "/board", token(null, alice, issuer, "armature", Instant.now().plusSeconds(300)),
                null).statusCode()).as("the same token, signed properly, is taken").isBetween(200, 206);
    }

    @Test
    void anotherOrganizationsResourcesAreNotFoundAndNeverShown() throws Exception {
        String alice = signedIn.token(SignedInClients.ALICE);
        String carol = signedIn.token(SignedInClients.CAROL);
        JsonNode board = JSON.readTree(send("POST", "/board", alice, "{\"title\":\"Acme secret plans\"}").body());
        String href = board.get("href").asString();
        for (HttpResponse<String> attempt : List.of(send("GET", href, carol, null),
                send("PATCH", href, carol, "{\"title\":\"Taken\"}"), send("DELETE", href, carol, null),
                send("POST", href + "/publish", carol, null), send("GET", "/eventStream?board=" + board.get("id")
                        .asString(), carol, null))) {
            assertThat(attempt.statusCode()).isEqualTo(404);
            assertThat(attempt.body()).doesNotContain("Acme secret plans");
        }
        assertThat(send("GET", "/board?limit=100", carol, null).body()).doesNotContain("Acme secret plans");
    }

    @Test
    void fieldsAClientMustNotSetAreIgnoredOrRefused() throws Exception {
        String alice = signedIn.token(SignedInClients.ALICE);
        HttpResponse<String> created = send("POST", "/board", alice, "{\"title\":\"Mass assignment\",\"state\":\"LOCKED\","
                + "\"version\":42,\"href\":\"/board/elsewhere\",\"organizationId\":\"globex\",\"organization\":\"globex\","
                + "\"owner\":{\"id\":\"someone\"},\"ownerId\":\"someone\"}");
        assertThat(created.statusCode()).isIn(201, 400);
        if (created.statusCode() == 201) {
            JsonNode board = JSON.readTree(created.body());
            assertThat(board.get("state").asString()).isEqualTo("DRAFT");
            assertThat(board.get("href").asString()).isEqualTo("/board/" + board.get("id").asString());
            assertThat(created.headers().firstValue("ETag")).hasValue("\"1\"");
            assertThat(send("GET", board.get("href").asString(), signedIn.token(SignedInClients.CAROL), null)
                    .statusCode()).as("still Default's").isEqualTo(404);
            assertThat(board.at("/_links/arm:share")).as("still Alice's to share").isNotNull();
        }
    }

    @Test
    void queriesThatLookLikeInjectionAreProblemsNotErrors() throws Exception {
        String alice = signedIn.token(SignedInClients.ALICE);
        for (String query : List.of("title=%27%20OR%201%3D1--", "sort=title%3BDROP%20TABLE%20board",
                "fields=__proto__,constructor", "limit=-1", "offset=-5", "limit=100000", "title.gt=%00",
                "%27=x", "fields=rows.gadgets.properties.dataSource.credentialValue", "sort=-title,-title,-title")) {
            HttpResponse<String> answer = send("GET", "/board?" + query, alice, null);
            assertThat(answer.statusCode()).as(query).isLessThan(500);
            assertThat(answer.body()).as(query).doesNotContain("SQL", "Exception", "at com.", "org.springframework");
        }
    }

    @Test
    void pathsThatClimbOutOfHelpAreRefused() throws Exception {
        for (String path : List.of("/help/problems/..%2F..%2Fapplication.properties", "/help/%2e%2e/%2e%2e/pom.xml",
                "/help/problems/%2e%2e%2f%2e%2e%2fapplication.properties", "/help/..;/..;/application.properties",
                "/help/problems/..%5c..%5capplication.properties")) {
            HttpResponse<String> answer = send("GET", path, null, null);
            assertThat(answer.statusCode()).as(path).isIn(400, 404);
            assertThat(answer.body()).as(path).doesNotContain("spring.", "<project");
        }
    }

    @Test
    void problemsNeverCarryInternals() throws Exception {
        String alice = signedIn.token(SignedInClients.ALICE);
        List<HttpResponse<String>> answers = List.of(send("POST", "/board", alice, "{\"title\": "),
                send("POST", "/board", alice, "[1,2,3]"), send("PATCH", "/board/" + UUID.randomUUID(), alice, "nonsense"),
                send("GET", "/board/" + "x".repeat(5000), alice, null),
                sendTyped("POST", "/board", alice, "<board/>", "application/xml"));
        for (HttpResponse<String> answer : answers) {
            assertThat(answer.statusCode()).isBetween(400, 499);
            assertThat(answer.body()).doesNotContain("Exception", "at com.", "org.springframework", "tools.jackson",
                    "\"trace\"", "stackTrace");
        }
    }

    @Test
    void responsesCarryTheSecurityHeaders() throws Exception {
        HttpResponse<String> answer = send("GET", "/board", signedIn.token(SignedInClients.ALICE), null);
        assertThat(answer.headers().firstValue("X-Content-Type-Options")).hasValue("nosniff");
        assertThat(answer.headers().firstValue("X-Frame-Options")).hasValue("DENY");
        assertThat(answer.headers().firstValue("Cache-Control")).hasValueSatisfying(
                value -> assertThat(value).contains("no-store"));
        assertThat(answer.headers().firstValue("Referrer-Policy")).hasValue("no-referrer");
        assertThat(answer.headers().firstValue("Content-Security-Policy")).hasValueSatisfying(value -> assertThat(value)
                .contains("default-src 'none'").contains("frame-ancestors 'none'"));
    }

    @Test
    void theManagementEndpointsShowOnlyHealthAndInfo() throws Exception {
        for (String path : List.of("/actuator/env", "/actuator/beans", "/actuator/configprops", "/actuator/heapdump",
                "/actuator/loggers", "/actuator/mappings")) {
            assertThat(send("GET", path, signedIn.token(SignedInClients.ALICE), null).statusCode()).as(path)
                    .isIn(401, 403, 404);
        }
    }

    @Test
    void platformAndOrganizationWideChangesNeedTheirPermission() throws Exception {
        String endpoint = "{\"name\":\"Probe\",\"address\":\"http://probe.example\",\"authType\":\"none\"}";
        assertThat(send("POST", "/api/endpoints", signedIn.token(SignedInClients.BOB), endpoint).statusCode())
                .as("Bob holds neither org:manage nor capability:manage").isEqualTo(403);
        HttpResponse<String> made = send("POST", "/api/endpoints", signedIn.token(SignedInClients.ALICE), endpoint);
        assertThat(made.statusCode()).isEqualTo(200);
        String href = "/api/endpoints/" + JSON.readTree(made.body()).get("id").asString();
        assertThat(send("DELETE", href, signedIn.token(SignedInClients.BOB), null).statusCode()).isEqualTo(403);
        assertThat(send("PUT", href, signedIn.token(SignedInClients.CAROL), endpoint).statusCode())
                .as("another organization's administrator").isEqualTo(404);
        assertThat(send("DELETE", href, signedIn.token(SignedInClients.CAROL), null).statusCode()).isEqualTo(404);
        assertThat(send("DELETE", href, signedIn.token(SignedInClients.ALICE), null).statusCode()).isEqualTo(204);
        for (String host : List.of("169.254.169.254", "localhost", "127.0.0.1", "10.0.0.1", "0x7f.1", "[::1]")) {
            assertThat(send("POST", "/approvedHost", signedIn.token(SignedInClients.ALICE),
                    "{\"host\":\"" + host + "\"}").statusCode()).as(host).isEqualTo(400);
        }

        assertThat(send("POST", "/hub", signedIn.token(SignedInClients.BOB),
                "{\"callback\":\"/hub-probe\"}").statusCode()).as("Bob holds no hub:subscribe").isEqualTo(403);
        for (String callback : List.of("http://169.254.169.254/latest/meta-data", "http://localhost:5432/",
                "file:///etc/passwd", "http://[::1]/", "http://127.0.0.1.nip.io/")) {
            assertThat(send("POST", "/hub", signedIn.token(SignedInClients.ALICE),
                    "{\"callback\":\"" + callback + "\"}").statusCode()).as(callback).isEqualTo(400);
        }
    }

    private HttpResponse<String> send(String method, String path, String token, String body)
            throws IOException, InterruptedException {
        return sendTyped(method, path, token, body, method.equals("PATCH") ? "application/merge-patch+json"
                : "application/json");
    }

    private HttpResponse<String> sendTyped(String method, String path, String token, String body, String type)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Accept", "application/json")
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body));
        if (body != null) {
            request.header("Content-Type", type);
        }
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (method.equals("PATCH") || (method.equals("POST") && path.matches("/board/[^/]+/\\w+"))) {
            request.header("If-Match", "\"1\"");
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static RSAKey otherKey() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var pair = generator.generateKeyPair();
        return new RSAKey.Builder((RSAPublicKey) pair.getPublic()).privateKey((RSAPrivateKey) pair.getPrivate())
                .keyID(UUID.randomUUID().toString()).build();
    }

    /** A token signed with {@code key}, or with Armature's own issuer key when it is null. */
    @SuppressWarnings("unchecked")
    private String token(RSAKey key, String subject, String issuer, String audience, Instant expires) {
        NimbusJwtEncoder encoder = key == null
                ? new NimbusJwtEncoder(context.getBean(JWKSource.class))
                : new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(issuer).subject(subject).audience(List.of(audience))
                .issuedAt(expires.minusSeconds(600)).expiresAt(expires).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims))
                .getTokenValue();
    }

    private static String base64(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }
}
