package com.addf.backend.armature.datasource;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

/**
 * Every {@link DataView} the application knows, by id, from every {@link DataViewProvider} bean
 * (SPEC-INC-05, 05a). Two views with one id stop the application from starting, as two data sources with
 * one {@code @type} do in {@link DataSourceRegistry}: silently choosing one would hide the conflict.
 */
@Component
public class DataViewCatalog {

    private final Map<String, DataView> views = new LinkedHashMap<>();

    public DataViewCatalog(List<DataViewProvider> providers) {
        for (DataViewProvider provider : providers) {
            for (DataView view : provider.dataViews()) {
                DataView earlier = views.putIfAbsent(view.id(), view);
                if (earlier != null) {
                    throw new IllegalStateException("Two data views are named '" + view.id() + "'.");
                }
            }
        }
    }

    public Optional<DataView> view(String id) {
        return Optional.ofNullable(id == null ? null : views.get(id.trim()));
    }

    public Collection<DataView> views() {
        return views.values();
    }

    /** One line per view, {@code id: description (shown as type)}, for the assistant's prompt and tools. */
    public String catalog() {
        if (views.isEmpty()) {
            return "(no data views)";
        }
        return String.join("\n", views.values().stream()
                .map(view -> "%s: %s (shown as %s)".formatted(view.id(), view.description(), view.gadgetType()))
                .toList());
    }
}
