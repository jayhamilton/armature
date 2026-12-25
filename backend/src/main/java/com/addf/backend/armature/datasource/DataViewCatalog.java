package com.addf.backend.armature.datasource;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

/**
 * Every {@link DataView} the application knows, by id, from every {@link DataViewProvider} bean
 * (SPEC-INC-05, 05a). Read from the providers on every lookup (SPEC-INC-06, 06b), so a capability's views
 * come and go with it. When two providers name one view, the first keeps it; capabilities are refused at
 * registration rather than shadowed (the capability registry checks), so this only orders what it is given.
 */
@Component
public class DataViewCatalog {

    private final List<DataViewProvider> providers;

    public DataViewCatalog(List<DataViewProvider> providers) {
        this.providers = List.copyOf(providers);
    }

    public Optional<DataView> view(String id) {
        return Optional.ofNullable(id == null ? null : all().get(id.trim()));
    }

    public Collection<DataView> views() {
        return all().values();
    }

    /** One line per view, {@code id: description (shown as type)}, for the assistant's prompt and tools. */
    public String catalog() {
        Collection<DataView> views = views();
        if (views.isEmpty()) {
            return "(no data views)";
        }
        return String.join("\n", views.stream()
                .map(view -> "%s: %s (shown as %s)".formatted(view.id(), view.description(), view.gadgetType()))
                .toList());
    }

    private Map<String, DataView> all() {
        Map<String, DataView> views = new LinkedHashMap<>();
        for (DataViewProvider provider : providers) {
            for (DataView view : provider.dataViews()) {
                views.putIfAbsent(view.id(), view);
            }
        }
        return views;
    }
}
