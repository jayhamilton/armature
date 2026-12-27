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

    /** A view everybody has. */
    public Optional<DataView> view(String id) {
        return view(id, null);
    }

    /** A view a member of this organization has. */
    public Optional<DataView> view(String id, String organizationId) {
        return Optional.ofNullable(id == null ? null : all(organizationId).get(id.trim()));
    }

    /** Every view the members of an organization have; with {@code null}, those everybody has. */
    public Collection<DataView> views(String organizationId) {
        return all(organizationId).values();
    }

    /** One line per view, {@code id: description (shown as type)}, for the assistant's prompt and tools. */
    public String catalog(String organizationId) {
        Collection<DataView> views = views(organizationId);
        if (views.isEmpty()) {
            return "(no data views)";
        }
        return String.join("\n", views.stream()
                .map(view -> "%s: %s (shown as %s)".formatted(view.id(), view.description(), view.gadgetType()))
                .toList());
    }

    private Map<String, DataView> all(String organizationId) {
        Map<String, DataView> views = new LinkedHashMap<>();
        for (DataViewProvider provider : providers) {
            for (DataView view : organizationId == null ? provider.dataViews()
                    : provider.dataViews(organizationId)) {
                views.putIfAbsent(view.id(), view);
            }
        }
        return views;
    }
}
