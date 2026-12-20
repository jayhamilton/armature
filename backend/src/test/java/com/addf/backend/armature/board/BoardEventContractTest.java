package com.addf.backend.armature.board;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Each board event's JSON has exactly the properties its schema in {@code contracts/events/} lists, all
 * of them required, and the schema names the event's type and version (SPEC-INC-02, decision 11). A new
 * transition without a schema, or a record field the schema does not list, fails here.
 */
class BoardEventContractTest {

    private static final Path CONTRACTS = Path.of("../contracts/events");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @ParameterizedTest
    @EnumSource(BoardEvent.class)
    void theEventMatchesItsSchema(BoardEvent transition) throws Exception {
        Board before = Board.create("b-1", new Ownership("org-1", "user-1"),
                new BoardDetails("Contract", "", "", "normal"), new Draft(), List.of(), Instant.parse("2026-12-20T00:00:00Z"));
        Board after = before.withState(new Published(), Instant.parse("2026-12-20T00:01:00Z"));
        BoardLifecycleEvent event = transition.fact(UUID.randomUUID(), before, after, "user-1");

        Path schemaFile = CONTRACTS.resolve(event.type() + ".v" + event.schemaVersion() + ".schema.json");
        assertThat(schemaFile).as("the schema for " + event.type()).exists();
        JsonNode schema = JSON.readTree(Files.readString(schemaFile));
        JsonNode json = JSON.valueToTree(event);

        assertThat(schema.get("x-armature-type").asString()).isEqualTo(event.type());
        assertThat(schema.get("x-armature-schema-version").asInt()).isEqualTo(event.schemaVersion());
        assertThat(names(json)).containsExactlyInAnyOrderElementsOf(names(schema.get("properties")));
        assertThat(schema.get("required").valueStream().map(JsonNode::asString).toList())
                .containsExactlyInAnyOrderElementsOf(names(json));
        assertThat(json.get("time").asString()).isEqualTo("2026-12-20T00:01:00Z");
    }

    private static List<String> names(JsonNode object) {
        List<String> names = new ArrayList<>();
        object.propertyNames().forEach(names::add);
        return names;
    }
}
