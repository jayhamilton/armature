package com.addf.backend.armature.capability;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The manifest schema in {@code contracts/capabilities} and {@link ManifestValidator} name the same members
 * for every object (SPEC-INC-06, decision 3), so the contract other teams read and the rules Armature applies
 * never drift apart.
 */
class ManifestSchemaTest {

    private static final Path SCHEMA = Path.of("../contracts/capabilities/capability-manifest.v1.schema.json");

    @Test
    void theSchemaAndTheValidatorNameTheSameMembers() throws IOException {
        JsonNode schema = JsonMapper.builder().build().readTree(Files.readString(SCHEMA));
        JsonNode defs = schema.get("$defs");
        JsonNode contributes = schema.at("/properties/contributes");
        JsonNode configuration = defs.get("configuration");
        JsonNode setting = configuration.at("/properties/properties/items");
        Map<String, JsonNode> objects = new LinkedHashMap<>();
        objects.put("manifest", schema);
        objects.put("engines", schema.at("/properties/engines"));
        objects.put("contributes", contributes);
        objects.put("endpoint", defs.get("endpoint"));
        objects.put("mcpServer", defs.get("mcpServer"));
        objects.put("toolFilter", defs.get("toolFilter"));
        objects.put("agent", defs.get("agent"));
        objects.put("app", defs.get("app"));
        objects.put("dataSource", defs.get("dataSource"));
        objects.put("gadget", defs.get("gadget"));
        objects.put("command", defs.get("command"));
        objects.put("request", defs.at("/command/properties/request"));
        objects.put("menuItem", defs.get("menuItem"));
        objects.put("configuration", configuration);
        objects.put("setting", setting);
        objects.put("option", setting.at("/properties/options/items"));
        objects.put("help", defs.get("help"));
        objects.put("event", defs.get("event"));
        objects.put("hub", defs.get("hub"));
        objects.put("skill", defs.get("skill"));

        assertThat(objects.keySet()).isEqualTo(ManifestValidator.MEMBERS.keySet());
        objects.forEach((kind, object) -> assertThat(names(object.get("properties")))
                .as(kind).isEqualTo(new TreeSet<>(ManifestValidator.MEMBERS.get(kind))));
        assertThat(names(contributes.at("/properties/menus/properties"))).isEqualTo(new TreeSet<>(ManifestValidator.MENU_LOCATIONS));
        assertThat(names(defs.at("/shortManifest/properties"))).as("short manifest")
                .isEqualTo(new TreeSet<>(ManifestValidator.SHORT_MEMBERS));
    }

    private static Set<String> names(JsonNode properties) {
        Set<String> names = new TreeSet<>();
        properties.properties().forEach(member -> names.add(member.getKey()));
        return names;
    }
}
