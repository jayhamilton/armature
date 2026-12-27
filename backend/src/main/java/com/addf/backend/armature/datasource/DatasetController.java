package com.addf.backend.armature.datasource;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.board.BoardLinks;
import com.addf.backend.armature.datasource.DatasetRepresentations.DatasetPreview;
import com.addf.backend.armature.datasource.DatasetRepresentations.DatasetResource;
import com.addf.backend.armature.datasource.DatasetRepresentations.DatasetWrite;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.tmf.InvalidPatchException;
import com.addf.backend.armature.tmf.PatchStrategies;
import com.addf.backend.armature.tmf.PatchStrategy;
import com.addf.backend.armature.tmf.QueryEngine;
import com.addf.backend.armature.tmf.QueryParameters;
import com.addf.backend.armature.tmf.TmfResponses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** {@code /dataset}: an organization's saved questions to its services, for gadgets and the assistant to show. */
@PrimaryAdapter
@RestController
@RequestMapping("/dataset")
@Tag(name = "Datasets", description = "Saved questions to a service, which gadgets show and the assistant answers from")
public class DatasetController {

    /** Enough rows to find the fields that only some of them have. */
    static final int MAX_ANSWER_ENTRIES = 20;
    /** Enough of a value to draw it. */
    static final int MAX_VALUE_ENTRIES = 50;

    private final DatasetService datasets;
    private final QueryEngine queries;
    private final PatchStrategies patches;
    private final Shortener shortener;
    private final JsonMapper json;

    DatasetController(DatasetService datasets, QueryEngine queries, PatchStrategies patches, Shortener shortener,
            JsonMapper json) {
        this.datasets = datasets;
        this.queries = queries;
        this.patches = patches;
        this.shortener = shortener;
        this.json = json;
    }

    @Operation(summary = "List your organization's datasets", description = "By name. Supports fields, filtering, sort, "
            + "offset, and limit. For someone who may make one, the Link header offers arm:create.")
    @ApiResponse(responseCode = "200", description = "OK. Each with the fields asked for.",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = DatasetResource.class))))
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<JsonNode>> list(Actor actor, @RequestParam MultiValueMap<String, String> query) {
        List<DatasetResource> all = datasets.datasets(actor).stream().map(dataset -> linked(actor, dataset)).toList();
        ResponseEntity<List<JsonNode>> page = TmfResponses.page(queries.apply(all, QueryParameters.parse(query),
                DatasetRepresentations.ATTRIBUTES));
        if (!datasets.mayCreate(actor)) {
            return page;
        }
        return ResponseEntity.status(page.getStatusCode()).headers(page.getHeaders())
                .header(HttpHeaders.LINK, "</dataset>; rel=\"arm:create\"; title=\"Make a dataset\"").body(page.getBody());
    }

    @Operation(summary = "Make a dataset", description = "On an endpoint an administrator defined. Say what to take from "
            + "its answer: columns, or a count or sum, or neither to keep it as it comes.")
    @ApiResponse(responseCode = "201", description = "Created. Location names the new resource.", useReturnTypeSchema = true)
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<DatasetResource> create(Actor actor, @RequestBody DatasetWrite request) {
        DatasetResource created = linked(actor, datasets.create(actor, request.definition()));
        return ResponseEntity.created(URI.create(created.href())).body(created);
    }

    @Operation(summary = "See what a dataset would give, without saving it", description = "Reads the endpoint now. "
            + "answer is the start of what the service said, value the start of what a gadget would get. Needs no name "
            + "or shape.")
    @PostMapping(path = "/preview", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public DatasetPreview preview(Actor actor, @RequestBody DatasetWrite request) {
        DatasetService.Preview preview = datasets.preview(actor, request.definition());
        Shortener.Short answer = shortener.shorten(preview.answer(), MAX_ANSWER_ENTRIES);
        Shortener.Short value = shortener.shorten(preview.value(), MAX_VALUE_ENTRIES);
        return new DatasetPreview("DatasetPreview", preview.milliseconds(), answer.value(), value.value(),
                value.shortened());
    }

    @Operation(summary = "Read a dataset", description = "Its definition, not its data. Supports fields.")
    @ApiResponse(responseCode = "200", description = "OK, with the fields asked for.",
            content = @Content(schema = @Schema(implementation = DatasetResource.class)))
    @GetMapping(path = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<JsonNode> read(Actor actor, @PathVariable String id,
            @RequestParam MultiValueMap<String, String> query) {
        return ResponseEntity.ok().body(queries.select(linked(actor, datasets.dataset(actor, id)),
                QueryParameters.fieldsOnly(query), DatasetRepresentations.ATTRIBUTES));
    }

    @Operation(summary = "Change a dataset", description = "Every gadget that names it shows the change when it next "
            + "reads its data. Offered as arm:configure.")
    @PatchMapping(path = "/{id}", consumes = { PatchStrategy.MERGE_PATCH_JSON, PatchStrategy.JSON_PATCH_JSON },
            produces = MediaType.APPLICATION_JSON_VALUE)
    public DatasetResource patch(Actor actor, @PathVariable String id,
            @RequestHeader(HttpHeaders.CONTENT_TYPE) String contentType, @RequestBody JsonNode patch) {
        JsonNode current = json.valueToTree(linked(actor, datasets.dataset(actor, id)));
        JsonNode patched = patches.apply(MediaType.parseMediaType(contentType), current, patch,
                DatasetRepresentations.EDITABLE);
        DatasetWrite edited;
        try {
            edited = json.treeToValue(patched, DatasetWrite.class);
        } catch (JacksonException wrongShape) {
            throw new InvalidPatchException("", "the patched dataset has the wrong shape: "
                    + wrongShape.getOriginalMessage());
        }
        return linked(actor, datasets.change(actor, id, edited.definition()));
    }

    @Operation(summary = "Remove a dataset", description = "Gadgets that name it then say that it is gone. Offered as "
            + "arm:remove.")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remove(Actor actor, @PathVariable String id) {
        datasets.remove(actor, id);
        return ResponseEntity.noContent().build();
    }

    private DatasetResource linked(Actor actor, Dataset dataset) {
        String href = DatasetRepresentations.href(dataset.id());
        Map<String, Object> links = new LinkedHashMap<>();
        links.put("self", Map.of("href", href));
        links.put("curies", List.of(BoardLinks.CURIE));
        if (datasets.mayChange(actor, dataset)) {
            links.put("arm:configure", Map.of("href", href, "title", "Change this dataset"));
            links.put("arm:remove", Map.of("href", href, "title", "Remove this dataset"));
        }
        return DatasetRepresentations.resource(dataset, links);
    }
}
