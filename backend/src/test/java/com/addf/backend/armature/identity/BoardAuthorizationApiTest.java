package com.addf.backend.armature.identity;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.problem.ProblemType;
import com.addf.backend.armature.problem.ProducesProblem;

import tools.jackson.databind.JsonNode;

/**
 * The INC-01c2 demo through the API (SPEC-INC-01c2). In the Default organization Alice is Org
 * Admin, Bob has no role, and Dave is a Support Agent; Carol is Org Admin of Globex.
 */
class BoardAuthorizationApiTest extends ApiTest {

    private static final MediaType MERGE_PATCH = MediaType.valueOf("application/merge-patch+json");

    private RestTestClient bob;
    private RestTestClient dave;
    private RestTestClient carol;
    private JsonNode alicesBoard;
    private JsonNode alicesGadget;

    @BeforeEach
    void aliceMakesABoardWithAGadget() {
        bob = signedIn.as(SignedInClients.BOB);
        dave = signedIn.as(SignedInClients.DAVE);
        carol = signedIn.as(SignedInClients.CAROL);
        alicesBoard = create(client, "Alice's board");
        alicesGadget = client.post().uri("/gadgetInstance").contentType(MediaType.APPLICATION_JSON)
                .header("If-Match", "\"1\"")
                .body("{\"@type\":\"TextGadget\",\"title\":\"Note\",\"board\":{\"id\":\"" + alicesBoard.get("id").asString()
                        + "\"},\"row\":{\"id\":\"" + alicesBoard.get("rows").get(0).get("id").asString()
                        + "\"},\"column\":0}")
                .exchange().expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
    }

    @Test
    void aMemberWithNoRoleNeitherListsNorFindsAnotherMembersBoard() {
        String href = alicesBoard.get("href").asString();
        assertThat(ids(bob, "/board?description=authorization")).doesNotContain(alicesBoard.get("id").asString());
        assertThat(ids(bob, "/gadgetInstance")).doesNotContain(alicesGadget.get("id").asString());
        expectProblem(bob.get().uri(href).exchange(), ProblemType.RESOURCE_NOT_FOUND);
        expectProblem(bob.get().uri(href + "/row").exchange(), ProblemType.RESOURCE_NOT_FOUND);
        expectProblem(bob.get().uri(alicesGadget.get("href").asString()).exchange(), ProblemType.RESOURCE_NOT_FOUND);
        expectProblem(bob.patch().uri(href).contentType(MERGE_PATCH).header("If-Match", "*")
                .body("{\"title\":\"Mine now\"}").exchange(), ProblemType.RESOURCE_NOT_FOUND);
        expectProblem(bob.delete().uri(href).header("If-Match", "*").exchange(), ProblemType.RESOURCE_NOT_FOUND);
    }

    @Test
    void aMemberOwnsWhatTheyCreateAndTheOrgAdminReachesItToo() {
        JsonNode bobsBoard = create(bob, "Bob's board");
        String href = bobsBoard.get("href").asString();
        assertThat(ids(bob, "/board?description=authorization")).contains(bobsBoard.get("id").asString());
        bob.patch().uri(href).contentType(MERGE_PATCH).header("If-Match", "*").body("{\"title\":\"Bob's, renamed\"}")
                .exchange().expectStatus().isOk();
        assertThat(ids(client, "/board?description=authorization"))
                .contains(bobsBoard.get("id").asString(), alicesBoard.get("id").asString());
        client.patch().uri(href).contentType(MERGE_PATCH).header("If-Match", "*").body("{\"title\":\"Tidied by Alice\"}")
                .exchange().expectStatus().isOk();
        client.delete().uri(href).header("If-Match", "*").exchange().expectStatus().isNoContent();
    }

    @Test
    @ProducesProblem("not-permitted")
    void aSupportAgentReadsEveryBoardButMayNotChangeOne() {
        String href = alicesBoard.get("href").asString();
        assertThat(ids(dave, "/board?description=authorization")).contains(alicesBoard.get("id").asString());
        dave.get().uri(href).exchange().expectStatus().isOk();
        dave.get().uri(alicesGadget.get("href").asString()).exchange().expectStatus().isOk();

        expectProblem(dave.patch().uri(href).contentType(MERGE_PATCH).header("If-Match", "*")
                .body("{\"title\":\"Support was here\"}").exchange(), ProblemType.NOT_PERMITTED)
                .jsonPath("$.detail").value(detail -> assertThat(detail.toString()).contains("board:edit"));
        expectProblem(dave.delete().uri(href).header("If-Match", "*").exchange(), ProblemType.NOT_PERMITTED)
                .jsonPath("$.detail").value(detail -> assertThat(detail.toString()).contains("board:archive"));
        expectProblem(dave.post().uri(href + "/row").contentType(MediaType.APPLICATION_JSON).header("If-Match", "*")
                .body("{\"structure\":\"one_col\"}").exchange(), ProblemType.NOT_PERMITTED);
        expectProblem(dave.patch().uri(alicesGadget.get("href").asString()).contentType(MERGE_PATCH)
                .header("If-Match", "*").body("{\"title\":\"Edited\"}").exchange(), ProblemType.NOT_PERMITTED);
        expectProblem(dave.delete().uri(alicesGadget.get("href").asString()).header("If-Match", "*").exchange(),
                ProblemType.NOT_PERMITTED);
    }

    @Test
    void anOrgAdminOfAnotherOrganizationFindsNothing() {
        assertThat(ids(carol, "/board")).doesNotContain(alicesBoard.get("id").asString());
        expectProblem(carol.get().uri(alicesBoard.get("href").asString()).exchange(), ProblemType.RESOURCE_NOT_FOUND);
        expectProblem(carol.delete().uri(alicesBoard.get("href").asString()).header("If-Match", "*").exchange(),
                ProblemType.RESOURCE_NOT_FOUND);
    }

    @Test
    void aChangeFromABrowserSessionWithoutItsCsrfTokenIsNotPermitted() throws Exception {
        signedIn.mvc().perform(patch(alicesBoard.get("href").asString())
                        .session(new MockHttpSession())
                        .with(oidcLogin().idToken(token -> token.subject(signedIn.userId(SignedInClients.ALICE))))
                        .contentType(MERGE_PATCH).header("If-Match", "*").content("{\"title\":\"No token\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value(ProblemType.NOT_PERMITTED.typeUri()))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("CSRF")));
    }

    private static JsonNode create(RestTestClient as, String title) {
        return as.post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"" + title + "\",\"description\":\"authorization\",\"rows\":[{\"structure\":\"one_col\"}]}")
                .exchange().expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
    }

    private static List<String> ids(RestTestClient as, String uri) {
        JsonNode list = as.get().uri(uri).exchange().expectStatus().isOk().expectBody(JsonNode.class)
                .returnResult().getResponseBody();
        return list.valueStream().map(item -> item.get("id").asString()).toList();
    }
}
