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
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// CRUD for endpoint definitions - see .work/specs/SPEC-73.md §1. This is
// deliberately scoped to CRUD only; the actual data-fetch proxy
// (POST /api/datasource/fetch, §3) and its required SSRF mitigations (§4)
// are a separate follow-up, not added here.
@PrimaryAdapter
@RestController
@CrossOrigin
@Tag(name = "Endpoints", description = "REST data-source endpoint definitions")
@RequestMapping("/api/endpoints")
public class EndpointController {

    private final EndpointStore store;
    private final AccessPolicy access;

    public EndpointController(EndpointStore store, AccessPolicy access) {
        this.store = store;
        this.access = access;
    }

    /**
     * Endpoints are the platform's, shared by every organization's gadgets, so changing one needs
     * {@code capability:manage} (SPEC-INC-10, 10c: before, anyone could, signed in or not).
     */
    private void mayChange(Actor actor) {
        if (!access.permits(actor, Permission.CAPABILITY_MANAGE,
                new ProtectedResource("Endpoint", "platform", actor.organizationId(), null, null))) {
            throw new NotPermittedException("Endpoints are shared by every organization, so changing one needs the "
                    + "'capability:manage' permission, which you do not have.");
        }
    }

    @Operation(summary = "List all configured endpoints")
    @GetMapping
    public List<Endpoint> list() {
        return store.findAll();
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
