package com.addf.backend.armature.datasource;

import java.util.List;

import com.addf.backend.armature.identity.AccessPolicy;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Permission;
import com.addf.backend.armature.identity.ProtectedResource;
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
 * {@code /api/endpoints}: the REST endpoints gadgets may read (SPEC-73). Everyone signed in may list them, to choose
 * one for a gadget; changing or testing one needs {@code capability:manage}.
 */
@PrimaryAdapter
@RestController
@Tag(name = "Endpoints", description = "REST data-source endpoint definitions")
@RequestMapping("/api/endpoints")
public class EndpointController {

    private final EndpointStore store;
    private final AccessPolicy access;
    private final EndpointTester tester;

    public EndpointController(EndpointStore store, AccessPolicy access, EndpointTester tester) {
        this.store = store;
        this.access = access;
        this.tester = tester;
    }

    /**
     * Endpoints are the platform's, shared by every organization's gadgets, so changing one needs
     * {@code capability:manage} (SPEC-INC-10, 10c: before, anyone could, signed in or not).
     */
    private void mayChange(Actor actor) {
        if (!permitted(actor)) {
            throw new NotPermittedException("Endpoints are shared by every organization, so changing one needs the "
                    + "'capability:manage' permission, which you do not have.");
        }
    }

    private boolean permitted(Actor actor) {
        return access.permits(actor, Permission.CAPABILITY_MANAGE,
                new ProtectedResource("Endpoint", "platform", actor.organizationId(), null, null));
    }

    @Operation(summary = "List all configured endpoints", description = "For someone who may change them, the Link "
            + "header offers arm:create.")
    @GetMapping
    public ResponseEntity<List<Endpoint>> list(Actor actor) {
        ResponseEntity.BodyBuilder ok = ResponseEntity.ok();
        if (permitted(actor)) {
            // A JSON array has no _links, so the collection's own link travels in the Link header (RFC 8288).
            ok.header(HttpHeaders.LINK, "</api/endpoints>; rel=\"arm:create\"; title=\"Define an endpoint\"");
        }
        return ok.body(store.findAll());
    }

    @Operation(summary = "Test an endpoint without saving it", description = "Reads the address with GET, as a gadget "
            + "would, and answers a short version of what it said. With id, a blank credentialValue means the saved "
            + "one. Needs capability:manage.")
    @PostMapping("/test")
    public EndpointTest test(Actor actor, @RequestParam(required = false) String id,
            @RequestBody EndpointWriteRequest request) {
        mayChange(actor);
        return tester.test(id, request);
    }

    @Operation(summary = "Create a new endpoint", description = "Needs capability:manage.")
    @PostMapping
    public Endpoint create(Actor actor, @RequestBody EndpointWriteRequest request) {
        mayChange(actor);
        return store.create(request);
    }

    @Operation(summary = "Update an existing endpoint", description = "Needs capability:manage.")
    @PutMapping("/{id}")
    public Endpoint update(Actor actor, @PathVariable String id, @RequestBody EndpointWriteRequest request) {
        mayChange(actor);
        return store.update(id, request).orElseThrow(() -> new ResourceNotFoundException("endpoint", id));
    }

    @Operation(summary = "Delete an endpoint", description = "Needs capability:manage.")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(Actor actor, @PathVariable String id) {
        mayChange(actor);
        if (!store.delete(id)) {
            throw new ResourceNotFoundException("endpoint", id);
        }
        return ResponseEntity.noContent().build();
    }
}
