package com.addf.backend.armature.datasource;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.jmolecules.architecture.hexagonal.SecondaryPort;
import tools.jackson.databind.JsonNode;

/**
 * One way of getting a gadget's data: inline JSON, a REST endpoint, and later an MCP tool (INC-07) or
 * a peer agent's skill (INC-08).
 *
 * <h2>Pattern</h2>
 * Strategy with registry. Each implementation is a Strategy for one {@code @type}; the
 * {@link DataSourceRegistry} selects it.
 *
 * <h2>Principle</h2>
 * Open/Closed. A new kind of source is a new class; the registry, the gadget data service, the other
 * strategies, and every web host stay as they are.
 *
 * <h2>Why here</h2>
 * Gadgets used to carry their own numbers or fetch from the browser. Fetching on the server keeps
 * credentials there, serves every host and the assistant through one link, and lets the server poll
 * so browsers do not (SPEC-INC-04, decision 5).
 *
 * <h2>How to extend</h2>
 * Implement this interface as a Spring bean, return its {@code @type} from {@link #type()}, and read
 * your own members from the spec. Throw {@link DataSourceInvalidException} for a configuration the
 * source cannot use and {@link DataSourceUnavailableException} when it does not answer. Shaping
 * ({@code select}, {@code map}) is done for you afterwards. The {@code armature-add-data-source} skill
 * walks through it.
 *
 * <h2>See also</h2>
 * {@code docs/patterns/strategy-registry.md}, {@link StaticJsonSource}, {@link RestSource}.
 */
@SecondaryPort
@DesignPattern(pattern = Pattern.STRATEGY_REGISTRY, role = "Strategy", doc = "docs/patterns/strategy-registry.md")
@SolidPrinciple(value = Principle.OPEN_CLOSED, note = "A new kind of data source is a new class registered by @type.")
public interface DataSourceStrategy {

    /** The {@code @type} this strategy reads, for example {@code RestSource}. */
    String type();

    /**
     * Reads the data the spec describes.
     *
     * @throws DataSourceInvalidException when the spec cannot be used
     * @throws DataSourceUnavailableException when the source does not answer with JSON
     */
    JsonNode fetch(DataSourceSpec spec);

    /**
     * The source this one stands for, read for a gadget of this organization. Most stand for themselves; a source that
     * names a saved one ({@code DatasetSource}) answers that one's spec, which is then resolved and read by its own
     * strategy. A source that reads through something an organization owns checks here that it is this one's.
     *
     * @throws DataSourceInvalidException when what it names is not there for this organization
     */
    default DataSourceSpec resolve(DataSourceSpec spec, String organizationId) {
        return spec;
    }

    /**
     * Whether a pushed change under {@code address} ({@link ExternalDataChanged}) may change what this
     * source reads. Sources that are never told of changes keep the default.
     */
    default boolean covers(DataSourceSpec spec, String address) {
        return false;
    }
}
