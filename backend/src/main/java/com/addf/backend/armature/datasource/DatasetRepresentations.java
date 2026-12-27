package com.addf.backend.armature.datasource;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.JsonNode;

/** How datasets look on the wire (TMF 630: {@code id}, {@code href}, {@code @type}). */
public final class DatasetRepresentations {

    /** What a patch may change. */
    static final Set<String> EDITABLE = Set.of("name", "description", "endpoint", "path", "select", "columns",
            "summarize", "shape", "pollSeconds");

    static final Set<String> ATTRIBUTES = Set.of("id", "href", "@type", "name", "description", "endpoint", "path",
            "select", "columns", "summarize", "shape", "pollSeconds", "owner", "lastUpdate", "_links");

    private DatasetRepresentations() {
    }

    public record EndpointRef(String id) {
    }

    public record DatasetOwner(String id, String href, @JsonProperty("@type") String type) {
    }

    public record DatasetResource(String id, String href, @JsonProperty("@type") String type, String name,
            String description, EndpointRef endpoint, String path, String select, List<Dataset.Column> columns,
            Dataset.Summary summarize, Dataset.Shape shape, int pollSeconds, DatasetOwner owner, Instant lastUpdate,
            @JsonProperty("_links") Map<String, Object> links) {
    }

    /** {@code POST /dataset}, {@code POST /dataset/preview}, and the editable part of a dataset. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record DatasetWrite(String name, String description, EndpointRef endpoint,
            @Schema(description = "Added to the endpoint's address; starts with / or ?.") String path,
            @Schema(description = "A JSON Pointer to the part of the answer to use; empty for all of it.") String select,
            List<Dataset.Column> columns, Dataset.Summary summarize, Dataset.Shape shape,
            @Schema(description = "How often an open board reads it again; 60 when left out.") Integer pollSeconds) {

        Dataset.Definition definition() {
            return new Dataset.Definition(name, description, endpoint == null ? null : endpoint.id(), path, select,
                    columns, summarize, shape, pollSeconds == null ? DataSourceSpec.DEFAULT_POLL_SECONDS : pollSeconds);
        }
    }

    /**
     * What a definition gives now, cut short to look at.
     *
     * @param answer what the service said
     * @param value what a gadget would get
     * @param shortened whether {@code value} is only the start of it
     */
    public record DatasetPreview(@JsonProperty("@type") String type, long milliseconds, JsonNode answer, JsonNode value,
            boolean shortened) {
    }

    static DatasetResource resource(Dataset dataset, Map<String, Object> links) {
        Dataset.Definition definition = dataset.definition();
        return new DatasetResource(dataset.id(), href(dataset.id()), "Dataset", definition.name(),
                definition.description(), new EndpointRef(definition.endpointId()), definition.path(),
                definition.select(), definition.columns(), definition.summarize(), definition.shape(),
                definition.pollSeconds(), new DatasetOwner(dataset.ownerId(), "/user/" + dataset.ownerId(), "User"),
                dataset.lastUpdate(), links);
    }

    static String href(String id) {
        return "/dataset/" + id;
    }
}
