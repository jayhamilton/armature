package com.addf.backend.armature.board.internal.jdbc;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.postgresql.util.PGobject;
import org.springframework.core.convert.converter.Converter;
import org.springframework.data.convert.ReadingConverter;
import org.springframework.data.convert.WritingConverter;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Converts gadget property values, and any {@link JsonDocument}, to and from PostgreSQL's JSONB.
 *
 * <h2>Pattern</h2>
 * Adapter: Spring Data JDBC (the client) expects a column value; the domain has a map of property
 * values (the adaptee). Two small converters adapt one to the other in each direction.
 *
 * <h2>Why here</h2>
 * Property values vary by gadget type, so they are JSON rather than columns (ADR-0003). Keeping
 * the conversion in one place means the rest of the adapter never sees JSON text.
 *
 * <h2>How to extend</h2>
 * Another JSONB value gets its own wrapper record and its own pair of converters, registered in
 * {@link JdbcBoardConfiguration}.
 *
 * <h2>See also</h2>
 * {@code docs/patterns/adapter.md}, {@code docs/adr/0003-postgresql-spring-data-jdbc.md}.
 */
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
final class JsonbConverters {

    private static final TypeReference<LinkedHashMap<String, Object>> MAP = new TypeReference<>() {
    };

    private JsonbConverters() {
    }

    static List<Converter<?, ?>> all(JsonMapper mapper) {
        return List.of(new Writing(mapper), new Reading(mapper), new WritingDocument(), new ReadingDocument());
    }

    @WritingConverter
    record Writing(JsonMapper mapper) implements Converter<GadgetProperties, PGobject> {
        @Override
        public PGobject convert(GadgetProperties properties) {
            PGobject json = new PGobject();
            json.setType("jsonb");
            try {
                json.setValue(mapper.writeValueAsString(properties.values()));
            } catch (SQLException impossible) {
                // PGobject declares SQLException but setValue on a plain PGobject never throws it.
                throw new IllegalStateException(impossible);
            }
            return json;
        }
    }

    @ReadingConverter
    record Reading(JsonMapper mapper) implements Converter<PGobject, GadgetProperties> {
        @Override
        public GadgetProperties convert(PGobject json) {
            Map<String, Object> values = json.getValue() == null ? Map.of() : mapper.readValue(json.getValue(), MAP);
            return new GadgetProperties(values);
        }
    }

    @WritingConverter
    record WritingDocument() implements Converter<JsonDocument, PGobject> {
        @Override
        public PGobject convert(JsonDocument document) {
            PGobject json = new PGobject();
            json.setType("jsonb");
            try {
                json.setValue(document.json());
            } catch (SQLException impossible) {
                throw new IllegalStateException(impossible);
            }
            return json;
        }
    }

    @ReadingConverter
    record ReadingDocument() implements Converter<PGobject, JsonDocument> {
        @Override
        public JsonDocument convert(PGobject json) {
            return new JsonDocument(json.getValue());
        }
    }
}
