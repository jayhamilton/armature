package com.addf.backend.armature.agent;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * The gadget types a board can hold, as the hosts' {@code library.json} describes them (INC-03b): their
 * component types, what each shows ({@code semanticTypes}), and their properties with default values.
 * The assistant composes boards only from these, so every gadget it proposes can be rendered.
 *
 * <p>Read once from {@code classpath:gadgets/library.json}, which the build copies from the React host.
 * Capability manifests contribute gadget types from INC-06; this class is where they will be added.
 */
@Component
public class GadgetLibrary {

    private static final TypeReference<List<Map<String, Object>>> RAW = new TypeReference<>() {
    };

    private final List<GadgetLibraryEntry> entries;
    private final Map<String, Map<String, Object>> raw = new LinkedHashMap<>();
    private final JsonMapper mapper;

    public GadgetLibrary(JsonMapper mapper) {
        this.mapper = mapper;
        try (InputStream in = new ClassPathResource("gadgets/library.json").getInputStream()) {
            List<Map<String, Object>> library = mapper.readValue(in, RAW);
            library.forEach(entry -> raw.put(String.valueOf(entry.get("componentType")), entry));
            this.entries = library.stream().map(entry -> mapper.convertValue(entry, GadgetLibraryEntry.class)).toList();
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }

    public List<GadgetLibraryEntry> entries() {
        return entries;
    }

    public Optional<GadgetLibraryEntry> entry(String componentType) {
        return entries.stream().filter(entry -> entry.componentType().equals(componentType)).findFirst();
    }

    /**
     * A new gadget's {@code properties} as the hosts keep them: the library entry itself under
     * {@code gadget} (SPEC-INC-01d, decision 10), with its title and any property values given set on the
     * matching properties. Values for keys the gadget does not have are dropped.
     */
    public Map<String, Object> newGadget(String componentType, String title, Map<String, Object> values) {
        Map<String, Object> gadget = copy(raw.get(componentType));
        gadget.remove("instanceId");
        if (title != null) {
            gadget.put("title", title);
        }
        Map<String, Object> wanted = new LinkedHashMap<>(values == null ? Map.of() : values);
        if (title != null) {
            wanted.putIfAbsent("title", title);
        }
        setValues(gadget, wanted);
        return Map.of("gadget", gadget);
    }

    /** An existing gadget's {@code properties} with some of its property values changed. */
    public Map<String, Object> changed(Map<String, Object> properties, Map<String, Object> values) {
        Map<String, Object> copy = copy(properties);
        if (copy.get("gadget") instanceof Map<?, ?>) {
            @SuppressWarnings("unchecked")
            Map<String, Object> gadget = (Map<String, Object>) copy.get("gadget");
            setValues(gadget, values);
        }
        return copy;
    }

    /** One line per gadget type, for a tool description: {@code NumberCardComponent (kpi): Add number cards...}. */
    public String catalog() {
        return entries.stream()
                .map(entry -> "%s (%s): %s".formatted(entry.componentType(),
                        entry.semanticTypes() == null ? "" : String.join(", ", entry.semanticTypes()),
                        entry.description()))
                .collect(Collectors.joining("\n"));
    }

    private void setValues(Map<String, Object> gadget, Map<String, Object> values) {
        for (Map<String, Object> property : properties(gadget)) {
            Object key = property.get("key");
            if (property.get("schema") != null && values.containsKey(String.valueOf(key))) {
                property.put("value", values.get(String.valueOf(key)));
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> properties(Object gadget) {
        List<Map<String, Object>> properties = new ArrayList<>();
        if (gadget instanceof Map<?, ?> map && map.get("propertyPages") instanceof List<?> pages) {
            for (Object page : pages) {
                if (page instanceof Map<?, ?> pageMap && pageMap.get("properties") instanceof List<?> list) {
                    list.forEach(property -> properties.add((Map<String, Object>) property));
                }
            }
        }
        return properties;
    }

    private Map<String, Object> copy(Map<String, Object> value) {
        return mapper.convertValue(mapper.valueToTree(value), new TypeReference<LinkedHashMap<String, Object>>() {
        });
    }
}
