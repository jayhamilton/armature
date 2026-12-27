package com.addf.backend.armature.datasource;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import com.addf.backend.armature.identity.AccessPolicy;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Permission;
import com.addf.backend.armature.identity.ProtectedResource;
import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import com.addf.backend.armature.problem.NotPermittedException;
import com.addf.backend.armature.problem.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Makes, changes, and previews datasets (SPEC-INC-14, decision 1). Whoever may make a board may make one, on an
 * endpoint an administrator connected. Everyone in the organization may use it; changing it is for the person who made
 * it and for those who may change every board in the organization.
 */
@Service
public class DatasetService {

    private final DatasetRepository datasets;
    private final EndpointStore endpoints;
    private final EndpointClient client;
    private final DataShaping shaping;
    private final AccessPolicy access;
    private final JsonMapper json;
    private final Clock clock = Clock.systemUTC();

    DatasetService(DatasetRepository datasets, EndpointStore endpoints, EndpointClient client, DataShaping shaping,
            AccessPolicy access, JsonMapper json) {
        this.datasets = datasets;
        this.endpoints = endpoints;
        this.client = client;
        this.shaping = shaping;
        this.access = access;
        this.json = json;
    }

    /**
     * What a definition gives now.
     *
     * @param answer what the service said, before anything was taken from it
     * @param value what a gadget would get
     */
    public record Preview(long milliseconds, JsonNode answer, JsonNode value) {
    }

    public List<Dataset> datasets(Actor actor) {
        return datasets.findByOrganization(actor.organizationId());
    }

    public Dataset dataset(Actor actor, String id) {
        return datasets.findById(id).filter(dataset -> dataset.organizationId().equals(actor.organizationId()))
                .orElseThrow(() -> new ResourceNotFoundException("dataset", id));
    }

    public Dataset create(Actor actor, Dataset.Definition definition) {
        requireCreate(actor);
        return datasets.save(new Dataset(UUID.randomUUID().toString(), actor.organizationId(), actor.userId(),
                known(actor, definition.validated()), clock.instant()));
    }

    public Dataset change(Actor actor, String id, Dataset.Definition definition) {
        Dataset current = changeable(actor, id);
        return datasets.save(new Dataset(id, current.organizationId(), current.ownerId(), known(actor, definition.validated()),
                clock.instant()));
    }

    public void remove(Actor actor, String id) {
        datasets.deleteById(changeable(actor, id).id());
    }

    /** Reads a definition without saving it, for its maker to look at. */
    public Preview preview(Actor actor, Dataset.Definition definition) {
        requireCreate(actor);
        DataSourceSpec spec = known(actor, definition.readable()).source(json);
        long started = System.nanoTime();
        JsonNode answer = client.send(definition.endpointId(), "GET", definition.path(), null)
                .json(client.name(definition.endpointId()));
        long milliseconds = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
        return new Preview(milliseconds, answer, shaping.shape(answer, spec));
    }

    public boolean mayCreate(Actor actor) {
        return access.permits(actor, Permission.BOARD_EDIT,
                new ProtectedResource("Dataset", "new", actor.organizationId(), actor.userId(), null));
    }

    public boolean mayChange(Actor actor, Dataset dataset) {
        return access.permits(actor, Permission.BOARD_EDIT, new ProtectedResource("Dataset", dataset.id(),
                dataset.organizationId(), dataset.ownerId(), null));
    }

    private void requireCreate(Actor actor) {
        if (!mayCreate(actor)) {
            throw new NotPermittedException("Making a dataset needs the 'board:edit' permission, which you do not have.");
        }
    }

    private Dataset changeable(Actor actor, String id) {
        Dataset dataset = dataset(actor, id);
        if (!mayChange(actor, dataset)) {
            throw new NotPermittedException("Only the person who made a dataset, or someone who may change every board in "
                    + "the organization, can change it.");
        }
        return dataset;
    }

    private Dataset.Definition known(Actor actor, Dataset.Definition definition) {
        if (definition.endpointId() == null
                || !endpoints.isFor(actor.organizationId(), definition.endpointId())) {
            throw new InvalidRequestException(List.of(new FieldProblem("/endpoint/id", "there is no endpoint '"
                    + definition.endpointId() + "'.")));
        }
        return definition;
    }
}
