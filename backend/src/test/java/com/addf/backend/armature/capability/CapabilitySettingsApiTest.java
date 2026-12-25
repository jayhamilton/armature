package com.addf.backend.armature.capability;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.problem.ProblemType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;

/**
 * A capability's settings (SPEC-INC-06, 06c): read and changed by those who manage capabilities, in the dynamic
 * form's property shape, each value checked against its setting; {@code null} returns a value to its default.
 */
class CapabilitySettingsApiTest extends ApiTest {

    private RestTestClient erin;
    private String id;

    @BeforeEach
    void aCapabilityWithSettings() {
        erin = signedIn.as(SignedInClients.ERIN);
        id = "units-" + UUID.randomUUID().toString().substring(0, 8);
        erin.post().uri("/capability").contentType(MediaType.APPLICATION_JSON).body("""
                {"@type":"CapabilityManifest","id":"%s","publisher":"tests","version":"1.0.0","displayName":"Units",
                 "engines":{"armature":"^1.0.0"},
                 "contributes":{"configuration":{"title":"Units","properties":[
                   {"key":"units.system","label":"System","controlType":"dropdown","value":"metric",
                    "options":[{"key":"metric","value":"Metric"},{"key":"imperial","value":"Imperial"}]},
                   {"key":"units.decimals","label":"Decimals","controlType":"number","value":1},
                   {"key":"units.section","label":"More","controlType":"section"},
                   {"key":"units.compact","label":"Compact","controlType":"checkbox","value":false}]}}}""".formatted(id))
                .exchange().expectStatus().isCreated();
    }

    @Test
    void settingsAreReadChangedAndReturnedToTheirDefaults() {
        JsonNode capability = body(erin.get().uri("/capability/" + id).exchange());
        assertThat(capability.at("/_links/arm:configuration/href").asString()).isEqualTo("/capability/" + id + "/configuration");
        assertThat(capability.at("/contributes/configuration").asInt()).isEqualTo(4);

        JsonNode settings = body(erin.get().uri("/capability/" + id + "/configuration").exchange());
        assertThat(settings.get("title").asString()).isEqualTo("Units");
        assertThat(settings.at("/values/units.system").asString()).isEqualTo("metric");
        assertThat(settings.at("/values/units.section").isMissingNode()).isTrue();
        assertThat(settings.at("/properties/0/controlType").asString()).isEqualTo("dropdown");

        JsonNode changed = body(erin.patch().uri("/capability/" + id + "/configuration")
                .contentType(MediaType.valueOf("application/merge-patch+json"))
                .body("{\"units.system\":\"imperial\",\"units.decimals\":2,\"units.compact\":true}").exchange());
        assertThat(changed.at("/values/units.system").asString()).isEqualTo("imperial");
        assertThat(changed.at("/values/units.decimals").asInt()).isEqualTo(2);
        assertThat(changed.at("/properties/0/value").asString()).isEqualTo("imperial");

        JsonNode reset = body(erin.patch().uri("/capability/" + id + "/configuration").contentType(MediaType.APPLICATION_JSON)
                .body("{\"units.system\":null}").exchange());
        assertThat(reset.at("/values/units.system").asString()).isEqualTo("metric");
        assertThat(reset.at("/values/units.compact").asBoolean()).isTrue();
    }

    @Test
    void aValueThatDoesNotFitItsSettingIsRefusedAndOnlyAdministratorsSeeSettings() {
        expectProblem(erin.patch().uri("/capability/" + id + "/configuration").contentType(MediaType.APPLICATION_JSON)
                .body("{\"units.system\":\"cubits\",\"units.decimals\":\"two\",\"units.nothing\":1}").exchange(),
                ProblemType.INVALID_REQUEST).jsonPath("$.errors.length()").isEqualTo(3);
        assertThat(body(client.get().uri("/capability/" + id).exchange()).at("/_links/arm:configuration").isMissingNode())
                .isTrue();
        expectProblem(client.get().uri("/capability/" + id + "/configuration").exchange(), ProblemType.NOT_PERMITTED);
    }

    private static JsonNode body(RestTestClient.ResponseSpec response) {
        return response.expectStatus().is2xxSuccessful().expectBody(JsonNode.class).returnResult().getResponseBody();
    }
}
