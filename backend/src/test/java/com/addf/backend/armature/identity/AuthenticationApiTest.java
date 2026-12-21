package com.addf.backend.armature.identity;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.problem.ProblemType;
import com.addf.backend.armature.problem.ProducesProblem;

/** Who may reach the board resources, and what everyone else gets (SPEC-INC-01c, A3, A6, decision 4). */
class AuthenticationApiTest extends ApiTest {

    @Test
    @ProducesProblem("authentication-required")
    void anAnonymousRequestToABoardResourceIsTheAuthenticationRequiredProblem() {
        for (String path : new String[] { "/board", "/board/any-id", "/board/any-id/row", "/gadgetInstance", "/sse" }) {
            expectProblem(signedIn.anonymous().get().uri(path).exchange()
                    .expectHeader().valueEquals(HttpHeaders.WWW_AUTHENTICATE,
                            "Bearer resource_metadata=\"http://localhost/.well-known/oauth-protected-resource\""),
                    ProblemType.AUTHENTICATION_REQUIRED);
        }
        expectProblem(signedIn.anonymous().post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"Nope\"}").exchange(), ProblemType.AUTHENTICATION_REQUIRED);
    }

    @Test
    void aRefusedTokenSaysSo() {
        var forged = signedIn.anonymous().get().uri("/board")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedIn.token(SignedInClients.ALICE) + "x")
                .exchange();
        expectProblem(forged.expectHeader().valueEquals(HttpHeaders.WWW_AUTHENTICATE,
                "Bearer error=\"invalid_token\", resource_metadata=\"http://localhost/.well-known/oauth-protected-resource\""),
                ProblemType.AUTHENTICATION_REQUIRED);
    }

    @Test
    void aBrowserIsSentToSignIn() {
        signedIn.anonymous().get().uri("/board").accept(MediaType.TEXT_HTML).exchange()
                .expectStatus().isFound()
                .expectHeader().valueEquals(HttpHeaders.LOCATION, "/oauth2/authorization/armature");
    }

    @Test
    void pathsTheHostsUseTodayStayOpenUntilTheyCanSignIn() {
        signedIn.anonymous().get().uri("/help/problems/authentication-required").exchange().expectStatus().isOk();
        signedIn.anonymous().get().uri("/openapi").exchange().expectStatus().isOk();
        signedIn.anonymous().get().uri("/api/endpoints").exchange().expectStatus().isOk();
        signedIn.anonymous().get().uri("/actuator/health").exchange().expectStatus().isOk();
    }

    @Test
    void theIssuerPublishesItsDiscoveryDocumentAndKeys() {
        signedIn.anonymous().get().uri("/.well-known/openid-configuration").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.issuer").isEqualTo("http://localhost:8080")
                .jsonPath("$.token_endpoint").isEqualTo("http://localhost:8080/oauth2/token");
        signedIn.anonymous().get().uri("/.well-known/oauth-authorization-server").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.device_authorization_endpoint").isEqualTo("http://localhost:8080/oauth2/device_authorization");
        signedIn.anonymous().get().uri("/oauth2/jwks").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.keys[0].kty").isEqualTo("RSA");
    }
}
