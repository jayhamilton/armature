package com.addf.backend.armature.identity;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.problem.ProblemType;

import tools.jackson.databind.JsonNode;

/**
 * Organizations are tenants (SPEC-INC-01c, A5, decision 6): Alice and Dave share the Default
 * organization, Carol is in Globex. Carol never sees, nor learns of, Alice's boards, even though she
 * is her own organization's admin. Within an organization, roles decide (BoardAuthorizationApiTest).
 */
class TenantIsolationApiTest extends ApiTest {

    private RestTestClient dave;
    private RestTestClient carol;
    private JsonNode board;
    private JsonNode gadget;

    @BeforeEach
    void aliceMakesABoardWithAGadget() {
        dave = signedIn.as(SignedInClients.DAVE);
        carol = signedIn.as(SignedInClients.CAROL);
        board = client.post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"Alice's board\",\"description\":\"tenancy\",\"rows\":[{\"structure\":\"one_col\"}]}")
                .exchange().expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
        String rowId = board.get("rows").get(0).get("id").asString();
        gadget = client.post().uri("/gadgetInstance").contentType(MediaType.APPLICATION_JSON)
                .header("If-Match", "\"1\"")
                .body("{\"@type\":\"TextGadget\",\"title\":\"Note\",\"board\":{\"id\":\"" + board.get("id").asString()
                        + "\"},\"row\":{\"id\":\"" + rowId + "\"},\"column\":0}")
                .exchange().expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
    }

    @Test
    void theCreatorOwnsTheBoardInTheirOrganization() {
        assertThat(board.get("owner").get("id").asString()).isEqualTo(signedIn.userId(SignedInClients.ALICE));
        assertThat(board.get("owner").get("href").asString()).isEqualTo("/user/" + signedIn.userId(SignedInClients.ALICE));
        assertThat(board.get("organization").get("id").asString()).isEqualTo("default");
    }

    @Test
    void aSupportAgentInTheSameOrganizationSeesIt() {
        dave.get().uri(board.get("href").asString()).exchange().expectStatus().isOk();
        assertThat(ids(dave, "/board?description=tenancy")).contains(board.get("id").asString());
    }

    @Test
    void anotherOrganizationNeitherListsNorFindsIt() {
        assertThat(ids(carol, "/board")).doesNotContain(board.get("id").asString());
        assertThat(ids(carol, "/gadgetInstance")).doesNotContain(gadget.get("id").asString());
        expectProblem(carol.get().uri(board.get("href").asString()).exchange(), ProblemType.RESOURCE_NOT_FOUND);
        expectProblem(carol.get().uri(gadget.get("href").asString()).exchange(), ProblemType.RESOURCE_NOT_FOUND);
        expectProblem(carol.get().uri(board.get("href").asString() + "/row").exchange(),
                ProblemType.RESOURCE_NOT_FOUND);
    }

    @Test
    void anotherOrganizationCannotChangeOrDeleteIt() {
        expectProblem(carol.patch().uri(board.get("href").asString()).contentType(MediaType.valueOf("application/merge-patch+json"))
                .header("If-Match", "*").body("{\"title\":\"Mine now\"}").exchange(), ProblemType.RESOURCE_NOT_FOUND);
        expectProblem(carol.delete().uri(gadget.get("href").asString()).exchange(), ProblemType.RESOURCE_NOT_FOUND);
        expectProblem(carol.delete().uri(board.get("href").asString()).exchange(), ProblemType.RESOURCE_NOT_FOUND);
        client.get().uri(board.get("href").asString()).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.title").isEqualTo("Alice's board");
    }

    @Test
    void ownerAndOrganizationCannotBePatched() {
        expectProblem(client.patch().uri(board.get("href").asString())
                .contentType(MediaType.valueOf("application/merge-patch+json")).header("If-Match", "*")
                .body("{\"organization\":{\"id\":\"globex\"}}").exchange(), ProblemType.INVALID_PATCH);
    }

    private static List<String> ids(RestTestClient client, String uri) {
        JsonNode list = client.get().uri(uri).exchange().expectStatus().isOk().expectBody(JsonNode.class)
                .returnResult().getResponseBody();
        return list.valueStream().map(item -> item.get("id").asString()).toList();
    }
}
