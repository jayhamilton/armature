package com.addf.backend.armature.board;

import java.util.Optional;

import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import com.addf.backend.armature.identity.ProtectedResource;
import com.addf.backend.armature.identity.ScopedResources;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;

/**
 * Tells identity whose a board is, so {@code hasPermission(#id, 'Board', ...)} can be decided. The
 * board module implements identity's interface, so the dependency still points from board to
 * identity (Dependency inversion).
 */
@SecondaryAdapter
@Component
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
class BoardScopedResources implements ScopedResources {

    static final String TYPE = "Board";

    private final BoardRepository repository;

    BoardScopedResources(BoardRepository repository) {
        this.repository = repository;
    }

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public String noun() {
        return "board";
    }

    @Override
    public String href(String id) {
        return BoardRepresentations.boardHref(id);
    }

    @Override
    public Optional<ProtectedResource> find(String id) {
        return repository.findById(id).map(BoardScopedResources::protectedResource);
    }

    /** What the access policy sees of a board: its organization, owner, and state. */
    static ProtectedResource protectedResource(Board board) {
        return new ProtectedResource(TYPE, board.id(), board.ownership().organizationId(), board.ownership().ownerId(),
                board.state().name());
    }
}
