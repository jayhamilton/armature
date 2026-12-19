package com.addf.backend.armature.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;


import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import com.addf.backend.armature.ApiTest;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The issuer's real flows, end to end, and the board API accepting what they issue (SPEC-INC-01c,
 * A2, decision 8). The device flow is what the {@code .http} walkthrough and a terminal use.
 */
class SignInFlowTest extends ApiTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    void theDeviceFlowIssuesATokenTheBoardApiAccepts() throws Exception {
        JsonNode device = json(signedIn.mvc().perform(post("/oauth2/device_authorization")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .content("client_id=armature-cli&scope=profile")).andReturn());
        assertThat(device.get("verification_uri").asString()).endsWith("/oauth2/device_verification");

        signedIn.approveDevice(device.get("user_code").asString(), SignedInClients.BOB);

        JsonNode token = json(signedIn.mvc().perform(post("/oauth2/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .content("grant_type=urn:ietf:params:oauth:grant-type:device_code&client_id=armature-cli&device_code="
                        + device.get("device_code").asString())).andReturn());
        String accessToken = token.get("access_token").asString();

        // 200 or 206: other tests share this application, so the list may be longer than one page.
        signedIn.anonymous().get().uri("/board").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange().expectStatus().is2xxSuccessful();
        signedIn.anonymous().post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken).body("{\"title\":\"From a terminal\"}")
                .exchange().expectStatus().isCreated()
                .expectBody().jsonPath("$.owner.id").isEqualTo(signedIn.userId(SignedInClients.BOB));
    }

    private static JsonNode json(MvcResult result) throws Exception {
        assertThat(result.getResponse().getStatus()).as(result.getResponse().getContentAsString()).isEqualTo(200);
        return JSON.readTree(result.getResponse().getContentAsString());
    }
}
