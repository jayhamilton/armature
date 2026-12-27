package com.addf.backend.armature.datasource;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.board.BoardLinks;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.problem.NotPermittedException;
import com.addf.backend.armature.problem.ResourceNotFoundException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /api/endpoints}: the REST endpoints an organization's gadgets may read (SPEC-73). Everyone signed in may list
 * them, to make datasets of what they answer; who may change or test one is {@link EndpointAccess}'s business.
 */
@PrimaryAdapter
@RestController
@Tag(name = "Endpoints", description = "REST data-source endpoint definitions")
@RequestMapping("/api/endpoints")
public class EndpointController {

    private final EndpointStore store;
    private final EndpointAccess access;
    private final EndpointTester tester;

    EndpointController(EndpointStore store, EndpointAccess access, EndpointTester tester) {
        this.store = store;
        this.access = access;
        this.tester = tester;
    }

    @Operation(summary = "List the endpoints your organization can read", description = "Its own, and those that "
            + "came with a capability. For someone who may change them, the Link "
            + "header offers arm:create.")
    @GetMapping
    public ResponseEntity<List<Endpoint>> list(Actor actor) {
        ResponseEntity.BodyBuilder ok = ResponseEntity.ok();
        if (access.mayManage(actor)) {
            // A JSON array has no _links, so the collection's own link travels in the Link header (RFC 8288).
            ok.header(HttpHeaders.LINK, "</api/endpoints>; rel=\"arm:create\"; title=\"Define an endpoint\"");
        }
        return ok.body(store.findFor(actor.organizationId()).stream().map(endpoint -> linked(actor, endpoint)).toList());
    }

    @Operation(summary = "Test an endpoint without saving it", description = "Reads the address with GET, as a gadget "
            + "would, and answers a short version of what it said. With id, a blank credentialValue means the saved "
            + "one. Needs org:manage or capability:manage.")
    @PostMapping("/test")
    public EndpointTest test(Actor actor, @RequestParam(required = false) String id,
            @RequestBody EndpointWriteRequest request) {
        access.requireManage(actor);
        return tester.test(actor.organizationId(), id, request);
    }

    @Operation(summary = "Create a new endpoint", description = "Needs org:manage or capability:manage.")
    @PostMapping
    public Endpoint create(Actor actor, @RequestBody EndpointWriteRequest request) {
        access.requireManage(actor);
        return linked(actor, store.create(actor.organizationId(), request));
    }

    @Operation(summary = "Update an existing endpoint", description = "Needs org:manage or capability:manage.")
    @PutMapping("/{id}")
    public Endpoint update(Actor actor, @PathVariable String id, @RequestBody EndpointWriteRequest request) {
        access.requireManage(actor);
        refuseContributed(id);
        return store.update(actor.organizationId(), id, request).map(endpoint -> linked(actor, endpoint))
                .orElseThrow(() -> new ResourceNotFoundException("endpoint", id));
    }

    @Operation(summary = "Delete an endpoint", description = "Needs org:manage or capability:manage.")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(Actor actor, @PathVariable String id) {
        access.requireManage(actor);
        refuseContributed(id);
        if (!store.delete(actor.organizationId(), id)) {
            throw new ResourceNotFoundException("endpoint", id);
        }
        return ResponseEntity.noContent().build();
    }

    /** A capability's endpoint is its manifest's, so it changes only with the capability. */
    private void refuseContributed(String id) {
        if (store.isContributed(id)) {
            throw new NotPermittedException("This endpoint came with a capability, so it changes only with it.");
        }
    }

    private Endpoint linked(Actor actor, SavedEndpoint endpoint) {
        String href = "/api/endpoints/" + endpoint.id();
        Map<String, Object> links = new LinkedHashMap<>();
        if (!store.isContributed(endpoint.id()) && access.mayManage(actor)) {
            links.put("curies", List.of(BoardLinks.CURIE));
            links.put("arm:configure", Map.of("href", href, "title", "Change this endpoint"));
            links.put("arm:remove", Map.of("href", href, "title", "Remove this endpoint"));
        }
        return new Endpoint(endpoint.id(), endpoint.name(), endpoint.address(), endpoint.description(), endpoint.tags(),
                endpoint.authType(), endpoint.authHeaderName(), endpoint.credentialUser(), links);
    }
}
