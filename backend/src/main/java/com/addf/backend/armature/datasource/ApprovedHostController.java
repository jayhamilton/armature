package com.addf.backend.armature.datasource;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import com.addf.backend.armature.board.BoardLinks;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.problem.ResourceNotFoundException;
import com.addf.backend.armature.tmf.QueryEngine;
import com.addf.backend.armature.tmf.QueryParameters;
import com.addf.backend.armature.tmf.TmfResponses;
import com.fasterxml.jackson.annotation.JsonProperty;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/** {@code /approvedHost}: the hosts an organization's endpoints may be on. Its id is the host itself. */
@PrimaryAdapter
@RestController
@RequestMapping("/approvedHost")
@Tag(name = "Approved hosts", description = "The hosts an organization's endpoints may be on")
public class ApprovedHostController {

    private static final Set<String> ATTRIBUTES = Set.of("id", "href", "@type", "host", "configured", "approvedBy",
            "approvedAt", "_links");

    private final ApprovedHostService hosts;
    private final QueryEngine queries;

    ApprovedHostController(ApprovedHostService hosts, QueryEngine queries) {
        this.hosts = hosts;
        this.queries = queries;
    }

    public record ApprovedBy(String id, String href, @JsonProperty("@type") String type) {
    }

    public record ApprovedHostResource(String id, String href, @JsonProperty("@type") String type, String host,
            @Schema(description = "Allowed by whoever runs Armature, for every organization; it cannot be removed here.")
            boolean configured, ApprovedBy approvedBy, Instant approvedAt,
            @JsonProperty("_links") Map<String, Object> links) {
    }

    /** {@code POST /approvedHost}. */
    public record ApprovedHostWrite(@Schema(description = "A name such as api.example.com.") String host) {
    }

    @Operation(summary = "List the hosts your organization's endpoints may be on", description = "Those allowed for "
            + "every organization come first. Supports fields, filtering, sort, offset, and limit. Needs org:manage or "
            + "capability:manage.")
    @ApiResponse(responseCode = "200", description = "OK. Each with the fields asked for.",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = ApprovedHostResource.class))))
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<JsonNode>> list(Actor actor, @RequestParam MultiValueMap<String, String> query) {
        ResponseEntity<List<JsonNode>> page = TmfResponses.page(queries.apply(all(actor), QueryParameters.parse(query),
                ATTRIBUTES));
        return ResponseEntity.status(page.getStatusCode()).headers(page.getHeaders())
                .header(HttpHeaders.LINK, "</approvedHost>; rel=\"arm:create\"; title=\"Approve a host\"")
                .body(page.getBody());
    }

    @Operation(summary = "Read one of them", description = "Supports fields.")
    @ApiResponse(responseCode = "200", description = "OK, with the fields asked for.",
            content = @Content(schema = @Schema(implementation = ApprovedHostResource.class)))
    @GetMapping(path = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<JsonNode> read(Actor actor, @PathVariable String id,
            @RequestParam MultiValueMap<String, String> query) {
        ApprovedHostResource found = all(actor).stream().filter(host -> host.id().equals(id)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("approved host", id));
        return ResponseEntity.ok().body(queries.select(found, QueryParameters.fieldsOnly(query), ATTRIBUTES));
    }

    @Operation(summary = "Approve a host", description = "Your organization's endpoints may then be on it. It has to be "
            + "on the public internet: a private or link local address is refused, now and whenever it is read.")
    @ApiResponse(responseCode = "201", description = "Created. Location names the new resource.", useReturnTypeSchema = true)
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApprovedHostResource> approve(Actor actor, @RequestBody ApprovedHostWrite request) {
        ApprovedHostResource approved = approved(hosts.approve(actor, request.host()));
        return ResponseEntity.created(URI.create(approved.href())).body(approved);
    }

    @Operation(summary = "Take an approval back", description = "Endpoints on the host stay, but are no longer read. "
            + "Offered as arm:remove.")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> withdraw(Actor actor, @PathVariable String id) {
        hosts.withdraw(actor, id);
        return ResponseEntity.noContent().build();
    }

    private List<ApprovedHostResource> all(Actor actor) {
        return Stream.concat(hosts.configured(actor).stream().map(host -> resource(host, true, null, null,
                Map.of("self", Map.of("href", href(host))))), hosts.approvals(actor).stream()
                .map(ApprovedHostController::approved)).toList();
    }

    private static ApprovedHostResource approved(ApprovedHost approval) {
        String href = href(approval.host());
        return resource(approval.host(), false, approval.approvedBy(), approval.approvedAt(), Map.of(
                "self", Map.of("href", href),
                "curies", List.of(BoardLinks.CURIE),
                "arm:remove", Map.of("href", href, "title", "Take this approval back")));
    }

    private static ApprovedHostResource resource(String host, boolean configured, String by, Instant at,
            Map<String, Object> links) {
        return new ApprovedHostResource(host, href(host), "ApprovedHost", host, configured,
                by == null ? null : new ApprovedBy(by, "/user/" + by, "User"), at, links);
    }

    private static String href(String host) {
        return "/approvedHost/" + host;
    }
}
