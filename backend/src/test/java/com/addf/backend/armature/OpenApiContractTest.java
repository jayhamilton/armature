package com.addf.backend.armature;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

/**
 * The committed OpenAPI description, {@code contracts/openapi/armature.openapi.yaml}, is exactly what the
 * running application describes at {@code /openapi.yaml}. The file is generated from the code (controllers,
 * their springdoc annotations, and {@code OpenApiConfig}), never written by hand, so it cannot drift: when a
 * change to the API changes the description, this test fails until the file is regenerated with
 * {@code ./mvnw test -Dtest=OpenApiContractTest -Dopenapi.write=true}.
 */
class OpenApiContractTest extends ApiTest {

    static final Path SPEC = Path.of("..", "contracts", "openapi", "armature.openapi.yaml");

    @Test
    void committedSpecificationMatchesTheRunningApplication() throws IOException {
        byte[] body = client.get().uri("/openapi.yaml").exchange().expectStatus().isOk()
                .expectBody().returnResult().getResponseBody();
        String generated = normalize(new String(body, StandardCharsets.UTF_8));

        if (Boolean.getBoolean("openapi.write")) {
            Files.createDirectories(SPEC.getParent());
            Files.writeString(SPEC, generated);
            return;
        }
        assertThat(SPEC).as("the committed OpenAPI description").exists();
        assertThat(normalize(Files.readString(SPEC)))
                .as("contracts/openapi/armature.openapi.yaml is out of date; regenerate it with "
                        + "./mvnw test -Dtest=OpenApiContractTest -Dopenapi.write=true")
                .isEqualTo(generated);
    }

    /** Line endings differ between a Windows checkout and the generator; the content must not. */
    private static String normalize(String yaml) {
        String unix = yaml.replace("\r\n", "\n");
        return unix.endsWith("\n") ? unix : unix + "\n";
    }
}
