package com.addf.backend.armature.audit;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.problem.ProblemType;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;

/**
 * The audit trail (SPEC-INC-10, 10a): changes, refusals, and sign ins are recorded with who and how they ended, and
 * an organization's trail is read only by those with {@code audit:read} in it.
 */
class AuditApiTest extends ApiTest {

    @Test
    void anOrganizationsTrailHoldsItsChangesRefusalsAndFailedSignIns() throws Exception {
        JsonNode board = client.post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"Audited\",\"rows\":[{\"structure\":\"one_col\"}]}")
                .exchange().expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
        String boardId = board.get("id").asString();
        client.post().uri("/board/" + boardId + "/publish").header("If-Match", "\"1\"").exchange()
                .expectStatus().isOk();

        RestTestClient bob = signedIn.as(SignedInClients.BOB);
        expectProblem(bob.get().uri("/auditEvent").exchange(), ProblemType.NOT_PERMITTED);
        signedIn.mvc().perform(post("/login").param("username", SignedInClients.BOB).param("password", "wrong")
                .with(csrf()));
        signedIn.anonymous().get().uri("/board").exchange().expectStatus().isUnauthorized();

        List<JsonNode> defaults = trail(signedIn.as(SignedInClients.DAVE), "");
        JsonNode published = find(defaults, "board.publish", boardId);
        assertThat(published.get("outcome").asString()).isEqualTo("succeeded");
        assertThat(published.get("organization").asString()).isEqualTo("default");
        assertThat(published.at("/actor/id").asString()).isEqualTo(signedIn.userId(SignedInClients.ALICE));
        assertThat(published.at("/resource/type").asString()).isEqualTo("board");
        assertThat(find(defaults, "board.create", boardId).get("outcome").asString()).isEqualTo("succeeded");
        assertThat(defaults).anySatisfy(entry -> {
            assertThat(entry.get("action").asString()).isEqualTo("auditEvent.read");
            assertThat(entry.get("outcome").asString()).isEqualTo("refused");
            assertThat(entry.at("/actor/id").asString()).isEqualTo(signedIn.userId(SignedInClients.BOB));
        });
        assertThat(defaults).anySatisfy(entry -> {
            assertThat(entry.get("action").asString()).isEqualTo("identity.sign-in-failed");
            assertThat(entry.at("/actor/name").asString()).isEqualTo(SignedInClients.BOB);
            assertThat(entry.get("detail").asString()).doesNotContain("wrong");
        });
        assertThat(defaults).as("nobody signed in belongs to no organization")
                .noneSatisfy(entry -> assertThat(entry.get("organization").isNull()).isTrue());

        List<JsonNode> filtered = trail(signedIn.as(SignedInClients.DAVE), "?outcome=refused&action=auditEvent.read");
        assertThat(filtered).isNotEmpty().allSatisfy(entry -> assertThat(entry.get("outcome").asString())
                .isEqualTo("refused"));

        RestTestClient carol = signedIn.as(SignedInClients.CAROL);
        assertThat(trail(carol, "")).noneSatisfy(entry -> assertThat(entry.at("/resource/id").asString())
                .isEqualTo(boardId));
        expectProblem(carol.get().uri(published.get("href").asString()).exchange(), ProblemType.RESOURCE_NOT_FOUND);
        signedIn.as(SignedInClients.DAVE).get().uri(published.get("href").asString()).exchange().expectStatus().isOk();
    }

    @Test
    void theTrailCannotBeWrittenOrRemovedThroughTheApi() {
        RestTestClient dave = signedIn.as(SignedInClients.DAVE);
        JsonNode any = trail(dave, "").getFirst();
        dave.post().uri("/auditEvent").contentType(MediaType.APPLICATION_JSON).body("{\"action\":\"made.up\"}")
                .exchange().expectStatus().isEqualTo(405);
        dave.delete().uri(any.get("href").asString()).exchange().expectStatus().isEqualTo(405);
        dave.patch().uri(any.get("href").asString()).contentType(MediaType.APPLICATION_JSON).body("{}")
                .exchange().expectStatus().isEqualTo(405);
    }

    @Test
    void aSupportAgentReadsTheTrailAndAPlainMemberDoesNot() {
        signedIn.as(SignedInClients.DAVE).get().uri("/auditEvent").exchange().expectStatus().is2xxSuccessful();
        client.get().uri("/auditEvent").exchange().expectStatus().is2xxSuccessful();
        expectProblem(signedIn.as(SignedInClients.ERIN).get().uri("/auditEvent").exchange(), ProblemType.NOT_PERMITTED);
    }

    @Test
    void actionsAreNamedFromTheMapping() {
        assertThat(AuditedRequests.action("POST", "/board/{id}/lock", Map.of())).isEqualTo("board.lock");
        assertThat(AuditedRequests.action("PATCH", "/board/{id}", Map.of())).isEqualTo("board.update");
        assertThat(AuditedRequests.action("POST", "/board", Map.of())).isEqualTo("board.create");
        assertThat(AuditedRequests.action("DELETE", "/board/{id}/row/{rowId}", Map.of())).isEqualTo("board.row.delete");
        assertThat(AuditedRequests.action("PUT", "/notificationPreference/me", Map.of())).isEqualTo("notificationPreference.me.replace");
        assertThat(AuditedRequests.action("POST", "/board/{id}/{transition:publish|lock}",
                Map.of("id", "b1", "transition", "lock"))).isEqualTo("board.lock");
        assertThat(AuditedRequests.action("POST", "/a2a", Map.of())).isEqualTo("a2a.request");
        assertThat(AuditedRequests.action("GET", "/auditEvent", Map.of())).isEqualTo("auditEvent.read");
    }

    private static List<JsonNode> trail(RestTestClient reader, String query) {
        JsonNode page = reader.get().uri("/auditEvent" + query + (query.isEmpty() ? "?" : "&") + "limit=100")
                .exchange().expectStatus().is2xxSuccessful().expectBody(JsonNode.class).returnResult().getResponseBody();
        List<JsonNode> entries = new ArrayList<>();
        page.forEach(entries::add);
        return entries;
    }

    private static JsonNode find(List<JsonNode> entries, String action, String resourceId) {
        return entries.stream().filter(entry -> entry.get("action").asString().equals(action)
                && resourceId.equals(entry.at("/resource/id").asString())).findFirst()
                .orElseThrow(() -> new AssertionError("No " + action + " of " + resourceId + " in " + entries));
    }
}
