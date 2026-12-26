package com.addf.backend.armature.answer;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Each pinned answer event's JSON has exactly the properties its schema in {@code contracts/events/}
 * lists, all of them required, and the schema names the event's type and version, as for board events.
 */
class AnswerEventContractTest {

    private static final Path CONTRACTS = Path.of("../contracts/events");
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Instant TIME = Instant.parse("2026-12-22T00:01:00Z");

    static Stream<PinnedAnswerFact> facts() {
        return Stream.of(
                new AnswerPinned(UUID.randomUUID(), TIME, "p-1", "org-1", "user-1", "a-1", "b-1", "g-1"),
                new PinnedAnswerRefreshed(UUID.randomUUID(), TIME, "p-1", "org-1", "b-1", "g-1", true, "pushed"),
                new PinnedAnswerRefreshFailed(UUID.randomUUID(), TIME, "p-1", "org-1", "b-1", "g-1",
                        "data-source-unavailable"));
    }

    @ParameterizedTest
    @MethodSource("facts")
    void theEventMatchesItsSchema(PinnedAnswerFact event) throws Exception {
        Path schemaFile = CONTRACTS.resolve(event.type() + ".v" + event.schemaVersion() + ".schema.json");
        assertThat(schemaFile).as("the schema for " + event.type()).exists();
        JsonNode schema = JSON.readTree(Files.readString(schemaFile));
        JsonNode json = JSON.valueToTree(event);

        assertThat(schema.get("x-armature-type").asString()).isEqualTo(event.type());
        assertThat(schema.get("x-armature-schema-version").asInt()).isEqualTo(event.schemaVersion());
        assertThat(names(json)).containsExactlyInAnyOrderElementsOf(names(schema.get("properties")));
        assertThat(schema.get("required").valueStream().map(JsonNode::asString).toList())
                .containsExactlyInAnyOrderElementsOf(names(json));
        assertThat(json.get("time").asString()).isEqualTo("2026-12-22T00:01:00Z");
        assertThat(Path.of("../docs/api/events/" + event.type() + ".md")).as("the catalog page").exists();
    }

    private static List<String> names(JsonNode object) {
        List<String> names = new ArrayList<>();
        object.propertyNames().forEach(names::add);
        return names;
    }
}
