package com.addf.backend.armature.datasource;

import java.util.Optional;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code { "@type": "DatasetSource", "dataset": { "id": "..." } }}: whatever a {@link Dataset} reads now.
 *
 * <h2>Pattern</h2>
 * Strategy with registry: a concrete Strategy for {@code @type} {@code DatasetSource}. It stands for another source,
 * so it answers {@link #resolve} and leaves the reading to that source's own strategy.
 *
 * <h2>Principle</h2>
 * Open/Closed: it was added without a change to the other strategies ({@code DataSourceOpenClosedTest}).
 *
 * <h2>Why here</h2>
 * A gadget that copied a dataset's address and columns would keep the old ones when its maker corrects it. This one
 * reads the dataset as it is each time.
 *
 * <h2>How to extend</h2>
 * A dataset over something other than REST resolves to that source's spec here.
 *
 * <h2>See also</h2>
 * {@link DataSourceStrategy#resolve}, {@link Dataset}, {@code docs/help/concepts/data-sources-and-endpoints.md}.
 */
@Component
@DesignPattern(pattern = Pattern.STRATEGY_REGISTRY, role = "ConcreteStrategy", doc = "docs/patterns/strategy-registry.md")
public class DatasetSource implements DataSourceStrategy {

    private final DatasetRepository datasets;
    private final JsonMapper json;

    public DatasetSource(DatasetRepository datasets, JsonMapper json) {
        this.datasets = datasets;
        this.json = json;
    }

    @Override
    public String type() {
        return "DatasetSource";
    }

    /** Another organization's dataset is said not to exist, as every resource of another organization is. */
    @Override
    public DataSourceSpec resolve(DataSourceSpec spec, String organizationId) {
        String id = spec.object("dataset").map(dataset -> dataset.get("id")).filter(JsonNode::isString)
                .map(JsonNode::asString)
                .orElseThrow(() -> new DataSourceInvalidException("a DatasetSource names its dataset.", "/dataset/id"));
        Optional<Dataset> found = datasets.findById(id).filter(dataset -> dataset.organizationId().equals(organizationId));
        return found.orElseThrow(() -> new DataSourceInvalidException("the dataset it names is gone.", "/dataset/id"))
                .definition().source(json);
    }

    @Override
    public JsonNode fetch(DataSourceSpec spec) {
        throw new DataSourceInvalidException("a dataset is read for an organization.", "/dataset/id");
    }
}
