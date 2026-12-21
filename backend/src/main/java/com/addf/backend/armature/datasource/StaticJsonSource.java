package com.addf.backend.armature.datasource;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * {@code { "@type": "StaticJsonSource", "value": <any JSON> }}: data written into the gadget itself,
 * for samples, mock ups, and numbers that do not change.
 *
 * <h2>Pattern</h2>
 * Strategy with registry: a concrete Strategy for {@code @type} {@code StaticJsonSource}.
 *
 * <h2>Principle</h2>
 * Open/Closed: it knows nothing of the other sources, and adding them changed nothing here
 * ({@code DataSourceOpenClosedTest}).
 *
 * <h2>Why here</h2>
 * The built in gadgets used to carry {@code chartData}; this is the same thing as a data source, so a
 * gadget can move from sample data to a live endpoint by changing one property.
 *
 * <h2>How to extend</h2>
 * Leave it alone; add a new strategy instead.
 *
 * <h2>See also</h2>
 * {@link DataSourceStrategy}, {@link RestSource}.
 */
@Component
@DesignPattern(pattern = Pattern.STRATEGY_REGISTRY, role = "ConcreteStrategy", doc = "docs/patterns/strategy-registry.md")
public class StaticJsonSource implements DataSourceStrategy {

    @Override
    public String type() {
        return "StaticJsonSource";
    }

    @Override
    public JsonNode fetch(DataSourceSpec spec) {
        JsonNode value = spec.json().get("value");
        if (value == null) {
            throw new DataSourceInvalidException("a StaticJsonSource needs a value.", "/value");
        }
        return value;
    }
}
