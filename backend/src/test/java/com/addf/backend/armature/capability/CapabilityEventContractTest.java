package com.addf.backend.armature.capability;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@link CapabilityEventReceived}'s JSON has exactly the properties its schema in {@code contracts/events/} lists,
 * all of them required, as for board and pinned answer events (SPEC-INC-09, 09a).
 */
class CapabilityEventContractTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Instant TIME = Instant.parse("2026-12-26T14:00:00Z");

    @Test
    void theEventMatchesItsSchema() throws Exception {
        CapabilityEventReceived event = new CapabilityEventReceived(UUID.randomUUID(), TIME, "fiber",
                "connection.degraded", "e-1", TIME, List.of("/demo/fiber"));
        JsonNode schema = JSON.readTree(Files.readString(Path.of("../contracts/events/" + event.type() + ".v"
                + event.schemaVersion() + ".schema.json")));
        JsonNode json = JSON.valueToTree(event);

        assertThat(schema.get("x-armature-type").asString()).isEqualTo(event.type());
        assertThat(names(json)).containsExactlyInAnyOrderElementsOf(names(schema.get("properties")));
        assertThat(schema.get("required").valueStream().map(JsonNode::asString).toList())
                .containsExactlyInAnyOrderElementsOf(names(json));
        assertThat(json.get("eventTime").asString()).isEqualTo("2026-12-26T14:00:00Z");
        assertThat(Path.of("../docs/api/events/" + event.type() + ".md")).as("the catalog page").exists();
    }

    private static List<String> names(JsonNode object) {
        List<String> names = new ArrayList<>();
        object.propertyNames().forEach(names::add);
        return names;
    }
}
