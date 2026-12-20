package com.addf.backend.armature.identity;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.problem.ProblemType;
import tools.jackson.databind.JsonNode;

/**
 * {@code /user} and {@code /role} (INC-01c3): read only, TMF 630 shaped, and a person sees only the
 * people of their own organization.
 */
class UserAndRoleApiTest extends ApiTest {

    @Test
    void peopleAreListedInTheirOwnOrganizationOnly() {
        List<String> emails = list(client, "/user").valueStream().map(user -> user.get("email").asString()).toList();
        assertThat(emails).contains(SignedInClients.ALICE, SignedInClients.BOB, SignedInClients.DAVE)
                .doesNotContain(SignedInClients.CAROL);

        JsonNode bob = list(client, "/user?email=" + SignedInClients.BOB).get(0);
        assertThat(bob.get("href").asString()).isEqualTo("/user/" + bob.get("id").asString());
        assertThat(bob.get("@type").asString()).isEqualTo("User");
        assertThat(bob.get("name").asString()).isEqualTo("Bob");
        assertThat(bob.get("organization").get("id").asString()).isEqualTo("default");
        assertThat(bob.has("passwordHash")).isFalse();
        assertThat(bob.has("enabled")).isFalse();

        client.get().uri(bob.get("href").asString() + "?fields=none").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.id").isEqualTo(bob.get("id").asString()).jsonPath("$.email").doesNotExist();
    }

    @Test
    void anotherOrganizationsPersonIsNotFound() {
        RestTestClient carol = signedIn.as(SignedInClients.CAROL);
        expectProblem(carol.get().uri("/user/" + signedIn.userId(SignedInClients.ALICE)).exchange(),
                ProblemType.RESOURCE_NOT_FOUND);
        assertThat(list(carol, "/user?email=" + SignedInClients.ALICE)).isEmpty();
        expectProblem(client.get().uri("/user/no-such-person").exchange(), ProblemType.RESOURCE_NOT_FOUND);
    }

    @Test
    void rolesAreListedWithTheirScopeAndPermissions() {
        assertThat(list(client, "/role")).hasSize(Role.values().length);
        List<String> boardRoles = list(client, "/role?scope=board&sort=name").valueStream()
                .map(role -> role.get("id").asString()).toList();
        assertThat(boardRoles).containsExactly("board-editor", "board-owner", "board-viewer");

        client.get().uri("/role/board-viewer").exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.href").isEqualTo("/role/board-viewer")
                .jsonPath("$.@type").isEqualTo("Role")
                .jsonPath("$.name").isEqualTo("Viewer")
                .jsonPath("$.permissions[0]").isEqualTo("board:read")
                .jsonPath("$.permissions.length()").isEqualTo(1);
        expectProblem(client.get().uri("/role/no-such-role").exchange(), ProblemType.RESOURCE_NOT_FOUND);
    }

    @Test
    void bothNeedSignIn() {
        expectProblem(signedIn.anonymous().get().uri("/user").exchange(), ProblemType.AUTHENTICATION_REQUIRED);
        expectProblem(signedIn.anonymous().get().uri("/role").exchange(), ProblemType.AUTHENTICATION_REQUIRED);
        expectProblem(signedIn.anonymous().get().uri("/roleAssignment").exchange(), ProblemType.AUTHENTICATION_REQUIRED);
    }

    private static JsonNode list(RestTestClient as, String uri) {
        return as.get().uri(uri).exchange().expectStatus().is2xxSuccessful().expectBody(JsonNode.class)
                .returnResult().getResponseBody();
    }
}
