package com.addf.backend.armature.agent;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * The gadget types a board can hold, as the hosts' {@code library.json} describes them (INC-03b), and the
 * types {@link GadgetTypeProvider}s contribute (INC-06b): their component types, what each shows
 * ({@code semanticTypes}), and their properties with default values. The assistant composes boards only from
 * these, so every gadget it proposes can be rendered.
 *
 * <p>The built in types are read once from {@code classpath:gadgets/library.json}, which the build copies from
 * the React host. A contributed type is its base type's entry with the contribution's name, words, and
 * defaults, and {@code componentType} left as the base, so every host draws it with an element it already has
 * (SPEC-INC-06, decision 10). Since SPEC-INC-07 a contributed type may also be drawn by {@value #MCP_APP}, the
 * element that shows a capability's own MCP App, whose entry ({@code classpath:gadgets/mcp-app-gadget.json}) is a
 * base only and never listed alone. Contributions are read on every lookup, so they come and go with their
 * contributor; providers are looked up lazily, since a provider may itself ask which types are built in.
 */
@Component
public class GadgetLibrary {

    private static final TypeReference<List<Map<String, Object>>> RAW = new TypeReference<>() {
    };

    /**
     * The element that draws a capability's MCP App (SPEC-INC-07, 07c): a type a contributed gadget may be drawn
     * by, but not one the library lists alone, since an app gadget without its app shows nothing.
     */
    public static final String MCP_APP = "McpAppGadget";

    /**
     * The property where a person picks an endpoint. It is never set from here: the hosts turn a pick into a data
     * source, so a value set alone would name an endpoint that nothing reads (SPEC-INC-14, 14a).
     */
    private static final String ENDPOINT_PICKER = "dataSource";

    private static final Set<String> TYPED_IN_DATA = Set.of("chartData", "tableData");
    private static final Set<String> WRITABLE = Set.of("string", "number", "integer", "boolean");
    /** What a gadget draws, and what it loads from elsewhere: a person chooses those. */
    private static final Set<String> NOT_FOR_THE_ASSISTANT = Set.of(ENDPOINT_PICKER, "chartData", "tableData", "videoUrl");

    private final Map<String, Map<String, Object>> builtIn = new LinkedHashMap<>();
    private final Map<String, Map<String, Object>> basesOnly = new LinkedHashMap<>();
    private final JsonMapper mapper;
    private final ObjectProvider<GadgetTypeProvider> providers;

    public GadgetLibrary(JsonMapper mapper, ObjectProvider<GadgetTypeProvider> providers) {
        this.mapper = mapper;
        this.providers = providers;
        try (InputStream in = new ClassPathResource("gadgets/library.json").getInputStream()) {
            mapper.readValue(in, RAW).forEach(entry -> builtIn.put(String.valueOf(entry.get("componentType")), entry));
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
        try (InputStream in = new ClassPathResource("gadgets/mcp-app-gadget.json").getInputStream()) {
            Map<String, Object> app = mapper.readValue(in, new TypeReference<Map<String, Object>>() { });
            basesOnly.put(MCP_APP, app);
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }

    /** Every type, built in first, then contributed. */
    public List<GadgetLibraryEntry> entries() {
        return raw().values().stream().map(entry -> mapper.convertValue(entry, GadgetLibraryEntry.class)).toList();
    }

    /** Every type as the hosts' library lists it, contributed ones with their {@code dataSource}. */
    public List<Map<String, Object>> rawEntries() {
        return raw().values().stream().map(this::copy).toList();
    }

    /** A type by its name: a built in {@code componentType} or a contributed {@code type}. */
    public Optional<GadgetLibraryEntry> entry(String type) {
        return Optional.ofNullable(type == null ? null : raw().get(type))
                .map(entry -> mapper.convertValue(entry, GadgetLibraryEntry.class));
    }

    /** Whether {@code library.json} has this {@code componentType}: what a contributed type may build on. */
    public boolean isBuiltIn(String componentType) {
        return builtIn.containsKey(componentType);
    }

    /** The element that draws a type: itself when built in, its base when contributed. */
    public String componentType(String type) {
        Map<String, Object> entry = type == null ? null : raw().get(type);
        return entry == null ? type : String.valueOf(entry.get("componentType"));
    }

    /**
     * A new gadget's {@code properties} as the hosts keep them: the library entry itself under
     * {@code gadget} (SPEC-INC-01d, decision 10), with its title and any property values given set on the
     * matching properties, and, for a contributed type bound to a data source, that source as
     * {@code dataSource}. Values for keys the gadget does not have are dropped.
     */
    public Map<String, Object> newGadget(String type, String title, Map<String, Object> values) {
        Map<String, Object> gadget = copy(raw().get(type));
        gadget.remove("instanceId");
        Object dataSource = gadget.remove("dataSource");
        if (title != null) {
            gadget.put("title", title);
        }
        Map<String, Object> wanted = new LinkedHashMap<>(values == null ? Map.of() : values);
        if (title != null) {
            wanted.putIfAbsent("title", title);
        }
        setValues(gadget, wanted);
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("gadget", gadget);
        if (dataSource != null) {
            properties.put("dataSource", dataSource);
        }
        return properties;
    }

    /** An existing gadget's {@code properties} with some of its property values changed. */
    public Map<String, Object> changed(Map<String, Object> properties, Map<String, Object> values) {
        Map<String, Object> copy = copy(properties);
        if (copy.get("gadget") instanceof Map<?, ?>) {
            @SuppressWarnings("unchecked")
            Map<String, Object> gadget = (Map<String, Object>) copy.get("gadget");
            setValues(gadget, values);
            if (values.get("title") instanceof String title) {
                gadget.put("title", title);
            }
        }
        return copy;
    }

    /**
     * The settings of a gadget the assistant may write, with their values: words, numbers, and switches. Not where
     * its data comes from, nor the data itself, which nobody should have made up for them.
     */
    public Map<String, Object> editable(String type, Map<String, Object> properties) {
        Map<String, Object> editable = new LinkedHashMap<>();
        for (Map<String, Object> property : properties(withPages(type, properties).get("gadget"))) {
            if (property.get("schema") instanceof Map<?, ?> schema && WRITABLE.contains(String.valueOf(schema.get("type")))
                    && !NOT_FOR_THE_ASSISTANT.contains(String.valueOf(property.get("key")))) {
                editable.put(String.valueOf(property.get("key")), property.get("value"));
            }
        }
        return editable;
    }

    /** The data typed into a gadget, for one that reads none: the library's sample until someone changes it. */
    public Optional<Object> sampleData(Map<String, Object> properties) {
        return properties(properties.get("gadget")).stream()
                .filter(property -> TYPED_IN_DATA.contains(String.valueOf(property.get("key"))))
                .map(property -> property.get("value")).filter(java.util.Objects::nonNull).findFirst();
    }

    /** The properties, with the library's property pages when the gadget was placed without any (through the API). */
    Map<String, Object> withPages(String type, Map<String, Object> properties) {
        if (!properties(properties.get("gadget")).isEmpty() || !raw().containsKey(type)) {
            return properties;
        }
        Map<String, Object> filled = new LinkedHashMap<>(properties);
        Map<String, Object> gadget = copy(raw().get(type));
        gadget.remove("instanceId");
        if (properties.get("gadget") instanceof Map<?, ?> given) {
            given.forEach((key, value) -> gadget.put(String.valueOf(key), value));
        }
        filled.put("gadget", gadget);
        return filled;
    }

    /** One line per gadget type, for a tool description: {@code NumberCardComponent (kpi): Add number cards...}. */
    public String catalog() {
        return entries().stream()
                .map(entry -> "%s (%s): %s".formatted(entry.type() == null ? entry.componentType() : entry.type(),
                        entry.semanticTypes() == null ? "" : String.join(", ", entry.semanticTypes()),
                        entry.description()))
                .collect(Collectors.joining("\n"));
    }

    /** Built in entries by {@code componentType}, then contributed ones by {@code type}; a contribution never hides a built in type. */
    private Map<String, Map<String, Object>> raw() {
        Map<String, Map<String, Object>> all = new LinkedHashMap<>(builtIn);
        providers.orderedStream().flatMap(provider -> provider.gadgetTypes().stream()).forEach(contribution -> {
            Map<String, Object> base = builtIn.getOrDefault(contribution.baseType(), basesOnly.get(contribution.baseType()));
            if (base != null && !all.containsKey(contribution.type())) {
                all.put(contribution.type(), contributed(base, contribution));
            }
        });
        return all;
    }

    private Map<String, Object> contributed(Map<String, Object> base, GadgetTypeContribution contribution) {
        Map<String, Object> entry = copy(base);
        entry.put("type", contribution.type());
        entry.put("capability", contribution.source());
        entry.put("title", contribution.title());
        putIfGiven(entry, "subtitle", contribution.subtitle());
        putIfGiven(entry, "description", contribution.description());
        putIfGiven(entry, "icon", contribution.icon());
        putIfGiven(entry, "helpTopic", contribution.helpTopic());
        if (contribution.semanticTypes() != null && !contribution.semanticTypes().isEmpty()) {
            entry.put("semanticTypes", List.copyOf(contribution.semanticTypes()));
        }
        Map<String, Object> values = new LinkedHashMap<>(contribution.values() == null ? Map.of() : contribution.values());
        values.putIfAbsent("title", contribution.title());
        setValues(entry, values);
        if (contribution.dataSource() != null) {
            entry.put("dataSource", copy(contribution.dataSource()));
        }
        return entry;
    }

    private static void putIfGiven(Map<String, Object> entry, String key, Object value) {
        if (value != null) {
            entry.put(key, value);
        }
    }

    private void setValues(Map<String, Object> gadget, Map<String, Object> values) {
        for (Map<String, Object> property : properties(gadget)) {
            Object key = property.get("key");
            if (property.get("schema") != null && !ENDPOINT_PICKER.equals(key) && values.containsKey(String.valueOf(key))) {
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
