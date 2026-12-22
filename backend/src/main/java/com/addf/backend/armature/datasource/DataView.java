package com.addf.backend.armature.datasource;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import tools.jackson.databind.json.JsonMapper;

/**
 * A named question that a data source can answer (SPEC-INC-05, decision 2): a data source with its
 * query ({@code select} and {@code map}), what it shows in words, and the gadget type that shows it best.
 * The assistant answers from views by name, so it never has to write a query into a payload it has not
 * seen.
 *
 * @param id a stable name, such as {@code fiber-connection}
 * @param title a short title for the gadget that shows it
 * @param description what the view tells a person, for the assistant to choose by
 * @param gadgetType the gadget type that shows it, such as {@code LineChartComponent}
 * @param values property values for that gadget, such as table columns
 * @param dataSource the data source with its query, exactly as a gadget stores it in
 *        {@code properties.dataSource}
 */
public record DataView(String id, String title, String description, String gadgetType, Map<String, Object> values,
        Map<String, Object> dataSource) {

    public DataView {
        // Copies that keep the order written: a map's pointers give shaped rows their column order.
        values = values == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(values));
        dataSource = Collections.unmodifiableMap(new LinkedHashMap<>(dataSource));
    }

    /** The view's data source as {@link GadgetDataService} reads it. */
    public DataSourceSpec spec(JsonMapper json) {
        return new DataSourceSpec(json.valueToTree(dataSource));
    }
}
