package com.addf.backend.armature.datasource;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.board.GadgetInstance;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.problem.ResourceNotFoundException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads a gadget's data: finds its data source, asks the {@link DataSourceRegistry} for the strategy,
 * and shapes the answer. The only class that calls strategies.
 */
@Service
public class GadgetDataService {

    /** Where a gadget instance keeps its data source (SPEC-INC-04, decision 2). */
    public static final String PROPERTY = "dataSource";

    private final BoardService boards;
    private final DataSourceRegistry registry;
    private final DataShaping shaping;
    private final JsonMapper json;
    private final List<DataSourceGuard> guards;
    /** Looked up lazily: a contributor may itself read gadget data, as the capability commands do. */
    private final ObjectProvider<GadgetDataLinks> links;
    private final Clock clock = Clock.systemUTC();

    public GadgetDataService(BoardService boards, DataSourceRegistry registry, DataShaping shaping, JsonMapper json,
            List<DataSourceGuard> guards, ObjectProvider<GadgetDataLinks> links) {
        this.guards = List.copyOf(guards);
        this.links = links;
        this.boards = boards;
        this.registry = registry;
        this.shaping = shaping;
        this.json = json;
    }

    /** The gadget's data, read as this actor (who must be able to read the gadget's board). */
    public GadgetData read(Actor actor, String gadgetId) {
        BoardService.PlacedGadget placed = boards.gadgetInstance(actor, gadgetId);
        DataSourceSpec spec = dataSource(placed.gadget())
                .orElseThrow(() -> new ResourceNotFoundException("data source on gadget instance", gadgetId));
        String href = GadgetDataController.gadgetHref(gadgetId);
        try {
            return new GadgetData(gadgetId, placed.board().id(), spec,
                    value(spec, placed.board().ownership().organizationId()), clock.instant());
        } catch (DataSourceInvalidException e) {
            throw e.forGadget(href);
        } catch (DataSourceUnavailableException e) {
            throw e.forGadget(href);
        }
    }

    /** What contributors offer for this gadget given its data (06c), by relation; read as this actor. */
    public Map<String, Object> links(Actor actor, String gadgetId, JsonNode value) {
        BoardService.PlacedGadget placed = boards.gadgetInstance(actor, gadgetId);
        Map<String, Object> all = new LinkedHashMap<>();
        links.orderedStream().forEach(contributor -> all.putAll(contributor.links(actor, placed, value)));
        return all;
    }

    /** The data a source describes, shaped, for this organization, without any gadget: for polling and answers. */
    public JsonNode value(DataSourceSpec named, String organizationId) {
        DataSourceSpec spec = resolve(named, organizationId);
        guards.forEach(guard -> guard.check(spec));
        return shaping.shape(registry.strategyFor(spec).fetch(spec), spec);
    }

    /** The source that is read for a source a gadget keeps: the same one, or the one a dataset describes now. */
    DataSourceSpec resolve(DataSourceSpec named, String organizationId) {
        DataSourceSpec source = registry.strategyFor(named).resolve(named, organizationId);
        return source == named ? source : resolve(source, organizationId);
    }

    /** The gadget's data source, when it has one. */
    public Optional<DataSourceSpec> dataSource(GadgetInstance gadget) {
        return dataSource(gadget.properties());
    }

    private Optional<DataSourceSpec> dataSource(Map<String, Object> properties) {
        Object source = properties.get(PROPERTY);
        if (!(source instanceof Map<?, ?>)) {
            return Optional.empty();
        }
        return Optional.of(new DataSourceSpec(json.valueToTree(source)));
    }
}
