package com.addf.backend.armature.capability;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.problem.ProblemType;
import com.addf.backend.armature.problem.ProducesProblem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Registering and managing capabilities over HTTP (SPEC-INC-06, 06a): a Capability Admin registers a manifest
 * and moves it through its lifecycle from its links; everyone signed in can read it; a manifest that breaks a
 * rule or misses this Armature's version is refused whole, with nothing stored.
 */
class CapabilityApiTest extends ApiTest {

    private static final Path EXAMPLE = Path.of("../contracts/capabilities/examples/weather.json");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private RestTestClient erin;
    private String id;

    @BeforeEach
    void erinManagesCapabilities() {
        erin = signedIn.as(SignedInClients.ERIN);
        id = "weather-" + UUID.randomUUID().toString().substring(0, 8);
    }

    @Test
    void aCapabilityAdminRegistersAManifestAndMovesItThroughItsLifecycle() throws IOException {
        JsonNode registered = body(erin.post().uri("/capability").contentType(MediaType.APPLICATION_JSON)
                .body(manifest(id, "1.0.0").toString()).exchange());
        assertThat(registered.get("@type").asString()).isEqualTo("Capability");
        assertThat(registered.get("href").asString()).isEqualTo("/capability/" + id);
        assertThat(registered.get("state").asString()).isEqualTo("INACTIVE");
        assertThat(registered.get("version").asString()).isEqualTo("1.0.0");
        assertThat(registered.at("/contributes/gadgets").asInt()).isEqualTo(1);
        assertThat(registered.at("/manifest/id").asString()).isEqualTo(id);
        assertThat(relations(registered)).containsExactly("self", "curies", "arm:activate", "arm:disable", "arm:unregister");

        JsonNode active = body(erin.post().uri(registered.at("/_links/arm:activate/href").asString()).exchange());
        assertThat(active.get("state").asString()).isEqualTo("ACTIVE");
        assertThat(relations(active)).containsExactly("self", "curies", "arm:disable");

        JsonNode disabled = body(erin.post().uri(active.at("/_links/arm:disable/href").asString()).exchange());
        assertThat(disabled.get("state").asString()).isEqualTo("DISABLED");
        assertThat(relations(disabled)).containsExactly("self", "curies", "arm:enable", "arm:unregister");

        JsonNode enabled = body(erin.post().uri(disabled.at("/_links/arm:enable/href").asString()).exchange());
        assertThat(enabled.get("state").asString()).isEqualTo("INACTIVE");

        erin.delete().uri(enabled.at("/_links/arm:unregister/href").asString()).exchange().expectStatus().isNoContent();
        client.get().uri("/capability/" + id).exchange().expectStatus().isNotFound();
    }

    @Test
    @ProducesProblem("transition-not-allowed")
    void everyoneReadsCapabilitiesButOnlyAdministratorsChangeThem() throws IOException {
        register(id, "1.0.0");
        JsonNode read = body(client.get().uri("/capability/" + id).exchange());
        assertThat(relations(read)).containsExactly("self", "curies");
        assertThat(body(client.get().uri("/capability?fields=state").exchange()).findValuesAsString("id")).contains(id);

        expectProblem(client.post().uri("/capability/" + id + "/activate").exchange(), ProblemType.NOT_PERMITTED);
        expectProblem(client.post().uri("/capability").contentType(MediaType.APPLICATION_JSON)
                .body(manifest(id + "-x", "1.0.0").toString()).exchange(), ProblemType.NOT_PERMITTED);
        signedIn.anonymous().get().uri("/capability").exchange().expectStatus().isUnauthorized();

        expectProblem(erin.post().uri("/capability/" + id + "/enable").exchange(), ProblemType.TRANSITION_NOT_ALLOWED);
        erin.post().uri("/capability/" + id + "/activate").exchange().expectStatus().isOk();
        expectProblem(erin.delete().uri("/capability/" + id).exchange(), ProblemType.TRANSITION_NOT_ALLOWED);
    }

    @Test
    @ProducesProblem("capability-manifest-invalid")
    void aManifestThatBreaksARuleIsRefusedWithEveryProblem() throws IOException {
        String invalid = Files.readString(Path.of("../contracts/capabilities/examples/invalid.json"));
        byte[] problem = expectProblem(erin.post().uri("/capability").contentType(MediaType.APPLICATION_JSON)
                .body(invalid).exchange(), ProblemType.CAPABILITY_MANIFEST_INVALID).returnResult().getResponseBody();
        List<String> pointers = new ArrayList<>();
        JSON.readTree(problem).get("errors").forEach(error -> pointers.add(error.get("pointer").asString()));
        assertThat(pointers).contains("/id", "/version", "/activationEvents/0", "/contributes/menus/gadget~1header/0/when");
    }

    @Test
    @ProducesProblem("capability-incompatible")
    void aManifestForAnotherArmatureIsRefusedAndNothingIsStored() throws IOException {
        ObjectNode later = manifest(id, "1.0.0");
        ((ObjectNode) later.get("engines")).put("armature", "^2.0.0");
        expectProblem(erin.post().uri("/capability").contentType(MediaType.APPLICATION_JSON).body(later.toString())
                .exchange(), ProblemType.CAPABILITY_INCOMPATIBLE).jsonPath("$.errors[0].pointer").isEqualTo("/engines/armature");
        client.get().uri("/capability/" + id).exchange().expectStatus().isNotFound();
    }

    @Test
    @ProducesProblem("capability-already-registered")
    void anIdIsRegisteredOnceAndUpgradedWithANewerManifest() throws IOException {
        register(id, "1.0.0");
        erin.post().uri("/capability/" + id + "/activate").exchange().expectStatus().isOk();
        expectProblem(erin.post().uri("/capability").contentType(MediaType.APPLICATION_JSON)
                .body(manifest(id, "1.1.0").toString()).exchange(), ProblemType.CAPABILITY_ALREADY_REGISTERED)
                .jsonPath("$._links.capability.href").isEqualTo("/capability/" + id);

        JsonNode upgraded = body(erin.put().uri("/capability/" + id + "/manifest").contentType(MediaType.APPLICATION_JSON)
                .body(manifest(id, "1.1.0").toString()).exchange());
        assertThat(upgraded.get("version").asString()).isEqualTo("1.1.0");
        assertThat(upgraded.get("state").asString()).isEqualTo("INACTIVE");
        expectProblem(erin.put().uri("/capability/" + id + "/manifest").contentType(MediaType.APPLICATION_JSON)
                .body(manifest(id + "-other", "1.2.0").toString()).exchange(), ProblemType.CAPABILITY_MANIFEST_INVALID)
                .jsonPath("$.errors[0].pointer").isEqualTo("/id");
    }

    private void register(String capabilityId, String version) throws IOException {
        erin.post().uri("/capability").contentType(MediaType.APPLICATION_JSON)
                .body(manifest(capabilityId, version).toString()).exchange().expectStatus().isCreated();
    }

    private static ObjectNode manifest(String capabilityId, String version) throws IOException {
        ObjectNode manifest = (ObjectNode) JSON.readTree(Files.readString(EXAMPLE));
        manifest.put("id", capabilityId);
        manifest.put("version", version);
        // Contributions are unique across capabilities (06b), so each copy names its own.
        String suffix = capabilityId.replace("-", "");
        ((ObjectNode) manifest.at("/contributes/dataSources/0")).put("id", capabilityId + "-today");
        ((ObjectNode) manifest.at("/contributes/gadgets/0")).put("@type", "Weather" + suffix + "Gadget")
                .put("dataSource", capabilityId + "-today");
        return manifest;
    }

    private static List<String> relations(JsonNode resource) {
        List<String> names = new ArrayList<>();
        resource.get("_links").properties().forEach(link -> names.add(link.getKey()));
        return names;
    }

    private static JsonNode body(RestTestClient.ResponseSpec response) {
        return response.expectStatus().is2xxSuccessful().expectBody(JsonNode.class).returnResult().getResponseBody();
    }
}
