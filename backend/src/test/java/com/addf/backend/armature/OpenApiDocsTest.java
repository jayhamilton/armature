package com.addf.backend.armature;

import org.junit.jupiter.api.Test;

/**
 * The OpenAPI description is served at {@code /openapi} and {@code /openapi.yaml}, so even
 * springdoc's endpoint has no version in its path (ADR-0020); the old {@code /v3/api-docs} is gone.
 */
class OpenApiDocsTest extends ApiTest {

    @Test
    void theOpenApiDescriptionIsAtAPathWithNoVersion() {
        client.get().uri("/openapi").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.paths['/board/{id}'].patch").exists();
        client.get().uri("/openapi.yaml").exchange().expectStatus().isOk();
        client.get().uri("/v3/api-docs").exchange().expectStatus().isNotFound();
        // Swagger UI follows the move: its configuration points at the new path.
        client.get().uri("/openapi/swagger-config").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.url").isEqualTo("/openapi");
    }
}
