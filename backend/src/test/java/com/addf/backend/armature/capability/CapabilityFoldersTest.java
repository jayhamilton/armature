package com.addf.backend.armature.capability;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import com.addf.backend.armature.problem.FieldProblem;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.io.FileSystemResource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Every folder in {@code capabilities/}, and the {@code armature-create-capability} skill's sample, passes the rules
 * registration applies, help pages included (SPEC-INC-13, 13a). Set {@code CAPABILITY_FOLDER} to check one other folder
 * instead, as that skill's {@code scripts/check-manifest.sh} does.
 */
class CapabilityFoldersTest {

    private static final Path REPO = Path.of("..").toAbsolutePath().normalize();

    @ParameterizedTest
    @MethodSource("folders")
    void theManifestHasNoProblems(Path folder) {
        JsonNode manifest = CapabilityFolder.read(new FileSystemResource(folder.resolve("manifest.json")),
                JsonMapper.builder().build());
        ManifestValidator validator = new ManifestValidator();
        List<FieldProblem> problems = ManifestValidator.isShort(manifest) ? validator.shortProblems(manifest)
                : validator.problems(manifest, true);
        assertThat(problems).as(folder.toString()).isEmpty();
    }

    static List<Path> folders() throws IOException {
        String only = System.getenv("CAPABILITY_FOLDER");
        if (only != null && !only.isBlank()) {
            return List.of(Path.of(only));
        }
        try (Stream<Path> children = Files.list(REPO.resolve("capabilities"))) {
            return Stream.concat(children.filter(child -> Files.exists(child.resolve("manifest.json"))),
                    Stream.of(REPO.resolve(".claude/skills/armature-create-capability/assets/mcp-server"))).sorted().toList();
        }
    }
}
