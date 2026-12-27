package com.addf.backend.armature.datasource;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

/**
 * An organization's datasets as {@link DataView}s, so the assistant answers from them and an answer can be pinned
 * (SPEC-INC-14, 14b).
 */
@Component
class DatasetViews implements DataViewProvider {

    /** Each view is a line in the assistant's prompt, so there are not more than a small model can choose from. */
    static final int MAX_VIEWS = 20;

    private static final Map<Dataset.Shape, String> SHOWN_AS = Map.of(Dataset.Shape.points, "BarChartComponent",
            Dataset.Shape.series, "LineChartComponent", Dataset.Shape.bubbles, "BubbleChartComponent",
            Dataset.Shape.rows, "TableComponent", Dataset.Shape.statistic, "StatisticComponent");

    private final DatasetRepository datasets;

    DatasetViews(DatasetRepository datasets) {
        this.datasets = datasets;
    }

    /** None that everybody has. */
    @Override
    public List<DataView> dataViews() {
        return List.of();
    }

    @Override
    public List<DataView> dataViews(String organizationId) {
        List<DataView> views = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (Dataset dataset : datasets.findByOrganization(organizationId).stream().limit(MAX_VIEWS).toList()) {
            Dataset.Definition definition = dataset.definition();
            String id = viewId(definition.name());
            if (!ids.add(id)) {
                id = id + "-" + dataset.id().substring(0, 8);
                ids.add(id);
            }
            String description = definition.description().isEmpty() ? definition.name()
                    : definition.name() + ". " + definition.description();
            views.add(new DataView(id, definition.name(), oneLine(description), SHOWN_AS.get(definition.shape()), Map.of(),
                    source(dataset.id())));
        }
        return views;
    }

    /** What a gadget that shows the dataset keeps as its data source. */
    static Map<String, Object> source(String datasetId) {
        return Map.of("@type", "DatasetSource", "dataset", Map.of("id", datasetId), "updateMode", UpdateMode.POLL.value());
    }

    /** A name a model can copy, unlike a UUID, and that no capability's view has. */
    private static String viewId(String name) {
        String words = name.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "-").replaceAll("^-|-$", "");
        return "dataset-" + words;
    }

    /** People write names and descriptions, and a line of their own in the prompt would read as an instruction. */
    private static String oneLine(String text) {
        return text.replaceAll("\\s+", " ").strip();
    }
}
