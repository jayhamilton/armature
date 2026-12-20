package com.addf.backend.armature.identity;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.identity.internal.RoleAssignmentStore;
import com.addf.backend.armature.problem.ProblemType;
import com.addf.backend.armature.problem.ProducesProblem;
import tools.jackson.databind.JsonNode;

/**
 * The INC-01c3 demo through the API (SPEC-INC-01c3): Alice shares her board with Bob, who has no
 * role of his own, and takes it back. Dave is a Support Agent in Default; Carol is Org Admin of Globex.
 */
class SharingApiTest extends ApiTest {

    private static final MediaType MERGE_PATCH = MediaType.valueOf("application/merge-patch+json");

    @Autowired
    RoleAssignmentStore assignments;

    private RestTestClient bob;
    private RestTestClient dave;
    private RestTestClient carol;
    private JsonNode board;
    private String boardId;
    private String href;

    @BeforeEach
    void aliceMakesABoard() {
        bob = signedIn.as(SignedInClients.BOB);
        dave = signedIn.as(SignedInClients.DAVE);
        carol = signedIn.as(SignedInClients.CAROL);
        board = createBoard(client, "Shared with care");
        boardId = board.get("id").asString();
        href = board.get("href").asString();
    }

    @Test
    void aViewerReadsTheBoardOnlyOnceItIsSharedAndNotAfter() {
        expectProblem(bob.get().uri(href).exchange(), ProblemType.RESOURCE_NOT_FOUND);
        JsonNode found = list(client, "/user?email=" + SignedInClients.BOB);
        assertThat(found).hasSize(1);
        String bobId = found.get(0).get("id").asString();

        JsonNode share = client.post().uri("/roleAssignment").contentType(MediaType.APPLICATION_JSON)
                .body(shareBody(bobId, "board-viewer", boardId))
                .exchange().expectStatus().isCreated()
                .expectHeader().value("Location", location -> assertThat(location).startsWith("/roleAssignment/"))
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(share.get("@type").asString()).isEqualTo("RoleAssignment");
        assertThat(share.get("user").get("name").asString()).isEqualTo("Bob");
        assertThat(share.get("role").get("href").asString()).isEqualTo("/role/board-viewer");
        assertThat(share.get("scope").get("href").asString()).isEqualTo(href);
        assertThat(share.get("scope").get("@referredType").asString()).isEqualTo("Board");

        assertThat(ids(list(bob, "/board?description=sharing"))).contains(boardId);
        bob.get().uri(href).exchange().expectStatus().isOk();
        expectProblem(bob.patch().uri(href).contentType(MERGE_PATCH).header("If-Match", "*")
                .body("{\"title\":\"Bob's now\"}").exchange(), ProblemType.NOT_PERMITTED)
                .jsonPath("$.detail").value(detail -> assertThat(detail.toString()).contains("board:edit"));
        expectProblem(bob.post().uri("/roleAssignment").contentType(MediaType.APPLICATION_JSON)
                .body(shareBody(signedIn.userId(SignedInClients.DAVE), "board-viewer", boardId)).exchange(),
                ProblemType.NOT_PERMITTED)
                .jsonPath("$.detail").value(detail -> assertThat(detail.toString()).contains("board:share"));
        assertThat(ids(list(client, "/roleAssignment?scope.id=" + boardId))).containsExactly(share.get("id").asString());

        client.delete().uri(share.get("href").asString()).exchange().expectStatus().isNoContent();
        expectProblem(bob.get().uri(href).exchange(), ProblemType.RESOURCE_NOT_FOUND);
        assertThat(list(client, "/roleAssignment?scope.id=" + boardId)).isEmpty();
    }

    @Test
    void anEditorChangesTheBoardButMayNotShareOrDeleteIt() {
        share(client, SignedInClients.BOB, "board-editor");
        bob.patch().uri(href).contentType(MERGE_PATCH).header("If-Match", "*").body("{\"title\":\"Edited by Bob\"}")
                .exchange().expectStatus().isOk();
        expectProblem(bob.post().uri("/roleAssignment").contentType(MediaType.APPLICATION_JSON)
                .body(shareBody(signedIn.userId(SignedInClients.DAVE), "board-viewer", boardId)).exchange(),
                ProblemType.NOT_PERMITTED);
        expectProblem(bob.delete().uri(href).header("If-Match", "*").exchange(), ProblemType.NOT_PERMITTED);
    }

    @Test
    void someoneSharedAsOwnerSharesOnwardAndMayDeleteTheBoard() {
        share(client, SignedInClients.BOB, "board-owner");
        JsonNode onward = share(bob, SignedInClients.DAVE, "board-editor");
        assertThat(onward.get("role").get("name").asString()).isEqualTo("Editor");
        bob.delete().uri(href).header("If-Match", "*").exchange().expectStatus().isNoContent();
    }

    @Test
    void aPersonMayLeaveABoardButNotRemoveSomeoneElse() {
        JsonNode bobsShare = share(client, SignedInClients.BOB, "board-viewer");
        JsonNode davesShare = share(client, SignedInClients.DAVE, "board-editor");

        expectProblem(bob.delete().uri(davesShare.get("href").asString()).exchange(), ProblemType.NOT_PERMITTED)
                .jsonPath("$.detail").value(detail -> assertThat(detail.toString()).contains("board:share"));
        // Dave, a Support Agent, reads every board in Default, so he sees who this one is shared with.
        assertThat(ids(list(dave, "/roleAssignment?scope.id=" + boardId)))
                .containsExactlyInAnyOrder(bobsShare.get("id").asString(), davesShare.get("id").asString());

        bob.delete().uri(bobsShare.get("href").asString()).exchange().expectStatus().isNoContent();
        expectProblem(bob.get().uri(href).exchange(), ProblemType.RESOURCE_NOT_FOUND);
    }

    @Test
    void sharingStaysInsideTheOrganizationAndGivesOnlyBoardRoles() {
        String carolId = signedIn.userId(SignedInClients.CAROL);
        String bobId = signedIn.userId(SignedInClients.BOB);
        expectProblem(post(client, shareBody(carolId, "board-viewer", boardId)), ProblemType.INVALID_REQUEST)
                .jsonPath("$.errors[0].pointer").isEqualTo("/user/id");
        expectProblem(post(client, shareBody("nobody-at-all", "board-viewer", boardId)), ProblemType.INVALID_REQUEST)
                .jsonPath("$.errors[0].pointer").isEqualTo("/user/id");
        expectProblem(post(client, shareBody(signedIn.userId(SignedInClients.ALICE), "board-editor", boardId)),
                ProblemType.INVALID_REQUEST)
                .jsonPath("$.detail").value(detail -> assertThat(detail.toString()).contains("owns this board"));
        expectProblem(post(client, shareBody(bobId, "support-agent", boardId)), ProblemType.INVALID_REQUEST)
                .jsonPath("$.errors[0].pointer").isEqualTo("/role/id");
        expectProblem(post(client, "{\"user\":{\"id\":\"" + bobId + "\"},\"role\":{\"id\":\"board-viewer\"},"
                + "\"scope\":{\"@referredType\":\"Organization\",\"id\":\"default\"}}"), ProblemType.INVALID_REQUEST)
                .jsonPath("$.errors[0].pointer").isEqualTo("/scope/@referredType");
        // A board Carol cannot read is not found, before anything else about the request.
        expectProblem(post(carol, shareBody(carolId, "board-viewer", boardId)), ProblemType.RESOURCE_NOT_FOUND);
    }

    @Test
    @ProducesProblem("already-shared")
    void aPersonHoldsOneRoleOnABoard() {
        JsonNode first = share(client, SignedInClients.BOB, "board-viewer");
        expectProblem(post(client, shareBody(signedIn.userId(SignedInClients.BOB), "board-editor", boardId)),
                ProblemType.ALREADY_SHARED)
                .jsonPath("$._links.current.href").isEqualTo(first.get("href").asString())
                .jsonPath("$.detail").value(detail -> assertThat(detail.toString()).contains("Bob", "Viewer"));
    }

    @Test
    void anotherOrganizationFindsNoAssignment() {
        JsonNode share = share(client, SignedInClients.BOB, "board-viewer");
        assertThat(ids(list(carol, "/roleAssignment"))).doesNotContain(share.get("id").asString());
        expectProblem(carol.get().uri(share.get("href").asString()).exchange(), ProblemType.RESOURCE_NOT_FOUND);
        expectProblem(carol.delete().uri(share.get("href").asString()).exchange(), ProblemType.RESOURCE_NOT_FOUND);
        client.get().uri(share.get("href").asString() + "?fields=role").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.role.id").isEqualTo("board-viewer").jsonPath("$.user").doesNotExist();
    }

    @Test
    void deletingABoardRemovesItsShares() {
        JsonNode share = share(client, SignedInClients.BOB, "board-viewer");
        assertThat(assignments.byId(share.get("id").asString())).isPresent();
        client.delete().uri(href).header("If-Match", "*").exchange().expectStatus().isNoContent();
        assertThat(assignments.byId(share.get("id").asString())).isEmpty();
        assertThat(assignments.onScope(Scope.BOARD, boardId)).isEmpty();
    }

    @Test
    void theOwnerReferenceOfASharedBoardLeadsToItsOwner() {
        share(client, SignedInClients.BOB, "board-viewer");
        String ownerHref = bob.get().uri(href).exchange().expectStatus().isOk().expectBody(JsonNode.class)
                .returnResult().getResponseBody().get("owner").get("href").asString();
        bob.get().uri(ownerHref).exchange().expectStatus().isOk().expectBody().jsonPath("$.name").isEqualTo("Alice");
    }

    private JsonNode share(RestTestClient as, String email, String role) {
        return post(as, shareBody(signedIn.userId(email), role, boardId)).expectStatus().isCreated()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
    }

    private static RestTestClient.ResponseSpec post(RestTestClient as, String body) {
        return as.post().uri("/roleAssignment").contentType(MediaType.APPLICATION_JSON).body(body).exchange();
    }

    private static String shareBody(String userId, String roleId, String boardId) {
        return "{\"user\":{\"id\":\"" + userId + "\"},\"role\":{\"id\":\"" + roleId + "\"},"
                + "\"scope\":{\"@referredType\":\"Board\",\"id\":\"" + boardId + "\"}}";
    }

    private static JsonNode createBoard(RestTestClient as, String title) {
        return as.post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"" + title + "\",\"description\":\"sharing\"}")
                .exchange().expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
    }

    private static JsonNode list(RestTestClient as, String uri) {
        return as.get().uri(uri).exchange().expectStatus().is2xxSuccessful().expectBody(JsonNode.class)
                .returnResult().getResponseBody();
    }

    private static List<String> ids(JsonNode list) {
        return list.valueStream().map(item -> item.get("id").asString()).toList();
    }
}
