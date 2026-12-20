package com.addf.backend.armature.board;

import java.util.Optional;

import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import com.addf.backend.armature.identity.ProtectedResource;
import com.addf.backend.armature.identity.ScopedResources;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;

/**
 * A gadget instance is protected as the board that holds it: whoever may change the board may
 * change its gadgets.
 */
@SecondaryAdapter
@Component
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
class GadgetInstanceScopedResources implements ScopedResources {

    private final BoardRepository repository;

    GadgetInstanceScopedResources(BoardRepository repository) {
        this.repository = repository;
    }

    @Override
    public String type() {
        return "GadgetInstance";
    }

    @Override
    public String noun() {
        return "gadget instance";
    }

    @Override
    public String href(String id) {
        return BoardRepresentations.gadgetHref(id);
    }

    @Override
    public Optional<ProtectedResource> find(String id) {
        return repository.findByGadgetInstanceId(id).map(BoardScopedResources::protectedResource);
    }
}
