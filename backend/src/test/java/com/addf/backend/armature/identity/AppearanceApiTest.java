package com.addf.backend.armature.identity;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.problem.ProblemType;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;

/** {@code /appearance/me} (SPEC-INC-17): each person's theme, kept for them, and only for them. */
class AppearanceApiTest extends ApiTest {

    private static JsonNode read(RestTestClient person) {
        return person.get().uri("/appearance/me").exchange().expectStatus().isOk().expectBody(JsonNode.class)
                .returnResult().getResponseBody();
    }

    @Test
    void aPersonsThemeIsKeptAndListsEveryTheme() {
        RestTestClient dave = signedIn.as(SignedInClients.DAVE);
        JsonNode before = read(dave);
        assertThat(before.get("href").asString()).isEqualTo("/appearance/me");
        assertThat(before.get("@type").asString()).isEqualTo("Appearance");
        assertThat(before.get("themes").valueStream().map(JsonNode::asString))
                .containsExactly("armature-dark", "armature-light", "light", "corporate", "cosmic", "report");

        dave.put().uri("/appearance/me").contentType(MediaType.APPLICATION_JSON).body("{\"theme\":\"cosmic\"}")
                .exchange().expectStatus().isOk().expectBody().jsonPath("$.theme").isEqualTo("cosmic");
        assertThat(read(dave).get("theme").asString()).isEqualTo("cosmic");
    }

    @Test
    void onePersonsThemeIsNotAnothers() {
        RestTestClient erin = signedIn.as(SignedInClients.ERIN);
        erin.put().uri("/appearance/me").contentType(MediaType.APPLICATION_JSON).body("{\"theme\":\"corporate\"}")
                .exchange().expectStatus().isOk();
        RestTestClient carol = signedIn.as(SignedInClients.CAROL);
        assertThat(read(carol).has("theme")).isFalse();
    }

    @Test
    void aThemeNoHostCanDrawIsRefused() {
        expectProblem(client.put().uri("/appearance/me").contentType(MediaType.APPLICATION_JSON)
                .body("{\"theme\":\"neon\"}").exchange(), ProblemType.INVALID_REQUEST)
                .jsonPath("$.errors[0].pointer").isEqualTo("/theme");
    }
}
