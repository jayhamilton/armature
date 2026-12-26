package com.addf.backend.armature.capability;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Checks a capability event's {@code event} member against the JSON Schema its manifest declares (SPEC-INC-09,
 * 09a, decision 6), with draft 2020-12 unless the schema names another. Compiled schemas are kept per capability,
 * version, and type, so an upgraded manifest's schema is used at once.
 */
@Component
class EventSchemas {

    private static final SchemaRegistry REGISTRY = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);
    /** The draft 2020-12 meta-schema, bundled with the validator, so no schema is fetched over the network. */
    private static final Schema META = REGISTRY.getSchema(SchemaLocation.of("https://json-schema.org/draft/2020-12/schema"));

    private final Map<String, Schema> compiled = new ConcurrentHashMap<>();

    /**
     * Checks a schema against the draft 2020-12 meta-schema and compiles it, so a manifest whose schema cannot be
     * used is refused when it is registered.
     *
     * @throws IllegalArgumentException naming the first thing wrong with it
     */
    static Schema compile(JsonNode schema) {
        List<Error> wrong = META.validate(schema);
        if (!wrong.isEmpty()) {
            throw new IllegalArgumentException(line(wrong.getFirst()));
        }
        return REGISTRY.getSchema(schema);
    }

    /** What is wrong with {@code event}, as {@code (pointer, message)} lines; empty when it fits or no schema is declared. */
    List<String> problems(Capability capability, CapabilityManifest.Event declared, JsonNode event) {
        if (declared.schema() == null) {
            return List.of();
        }
        Schema schema = compiled.computeIfAbsent(capability.id() + "@" + capability.manifest().version() + "#"
                + declared.type(), key -> compile(declared.schema()));
        return schema.validate(event).stream().map(EventSchemas::line).toList();
    }

    private static String line(Error error) {
        return error.getInstanceLocation() + ": " + error.getMessage();
    }
}
