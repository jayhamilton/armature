package com.addf.backend.armature.datasource;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.springframework.stereotype.Component;

/**
 * Every {@link DataSourceStrategy} in the application, by {@code @type}.
 *
 * <h2>Pattern</h2>
 * Strategy with registry: this is the registry. It is the only class that sees every strategy, and it
 * never names one.
 *
 * <h2>Principle</h2>
 * Open/Closed: Spring hands it every strategy bean, so registering a new one is declaring the bean.
 *
 * <h2>Why here</h2>
 * Callers ask for a source by the {@code @type} the gadget stores, so no caller branches on type
 * (the plan's ArchUnit rule against {@code switch} on {@code @type}).
 *
 * <h2>How to extend</h2>
 * Nothing to change here; add a strategy bean. Two beans with one {@code @type} stop the application
 * from starting, because silently choosing one would hide the conflict.
 *
 * <h2>See also</h2>
 * {@code docs/patterns/strategy-registry.md}; {@code TypeRegistry} in {@code @armature/core}, the same
 * idea in the browser.
 */
@Component
@DesignPattern(pattern = Pattern.STRATEGY_REGISTRY, role = "Registry", doc = "docs/patterns/strategy-registry.md")
@SolidPrinciple(value = Principle.OPEN_CLOSED, note = "Registering a data source is declaring its bean.")
public class DataSourceRegistry {

    private final Map<String, DataSourceStrategy> strategies = new TreeMap<>();

    public DataSourceRegistry(List<DataSourceStrategy> all) {
        for (DataSourceStrategy strategy : all) {
            DataSourceStrategy earlier = strategies.putIfAbsent(strategy.type(), strategy);
            if (earlier != null) {
                throw new IllegalStateException("Two data sources claim @type " + strategy.type() + ": "
                        + earlier.getClass().getName() + " and " + strategy.getClass().getName());
            }
        }
    }

    /** The strategy for the spec's {@code @type}. */
    public DataSourceStrategy strategyFor(DataSourceSpec spec) {
        DataSourceStrategy strategy = strategies.get(spec.type());
        if (strategy == null) {
            throw new DataSourceInvalidException("no data source has @type '" + spec.type() + "' (known: "
                    + String.join(", ", types()) + ").", "/@type");
        }
        return strategy;
    }

    /** Every registered {@code @type}, sorted. */
    public List<String> types() {
        return List.copyOf(strategies.keySet());
    }
}
