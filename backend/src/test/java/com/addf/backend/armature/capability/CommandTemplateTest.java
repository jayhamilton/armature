package com.addf.backend.armature.capability;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** How a command's body is filled from the gadget, its data, and the capability's settings (SPEC-INC-06, 06c). */
class CommandTemplateTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    void placeholdersAreFilledInTextAndAWholePlaceholderKeepsItsType() {
        JsonNode body = JSON.readTree("""
                {"description":"${data.label} is ${data.value}","severity":"${config.fiber.ticketSeverity}",
                 "count":"${data.count}","urgent":"${config.urgent}","missing":"${data.nothing}",
                 "tags":["${gadget.type}","fixed"],"priority":3}""");
        JsonNode filled = CommandTemplate.fill(body, Map.of("data.label", "Main office", "data.value", "Down",
                "config.fiber.ticketSeverity", "major", "data.count", 3, "config.urgent", true,
                "gadget.type", "ConnectionHealthGadget"));

        assertThat(filled.get("description").asString()).isEqualTo("Main office is Down");
        assertThat(filled.get("severity").asString()).isEqualTo("major");
        assertThat(filled.get("count").isNumber()).isTrue();
        assertThat(filled.get("count").asInt()).isEqualTo(3);
        assertThat(filled.get("urgent").asBoolean()).isTrue();
        assertThat(filled.get("missing").asString()).isEmpty();
        assertThat(filled.at("/tags/0").asString()).isEqualTo("ConnectionHealthGadget");
        assertThat(filled.get("priority").asInt()).isEqualTo(3);
        assertThat(CommandTemplate.fill(null, Map.of()).isObject()).isTrue();
    }
}
