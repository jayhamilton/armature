package com.addf.backend.armature.identity;

import java.util.List;
import java.util.Optional;

import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import org.springframework.stereotype.Service;

/**
 * Reads and sets a person's appearance (SPEC-INC-17). The theme must be one of the catalog's; a person who has never
 * chosen has none, and the hosts keep whatever the browser had.
 */
@Service
public class Appearances {

    private final AppearanceRepository repository;
    private final ThemeCatalog catalog;

    public Appearances(AppearanceRepository repository, ThemeCatalog catalog) {
        this.repository = repository;
        this.catalog = catalog;
    }

    /** The person's appearance, if they have chosen one. */
    public Optional<Appearance> of(Actor person) {
        return repository.findByOwner(person.userId());
    }

    /**
     * Sets the person's theme.
     *
     * @throws InvalidRequestException when the theme is not one the catalog has
     */
    public Appearance set(Actor person, String theme) {
        if (!catalog.has(theme)) {
            throw new InvalidRequestException(List.of(new FieldProblem("/theme",
                    "must be one of " + String.join(", ", catalog.ids()) + ".")));
        }
        return repository.save(new Appearance(person.userId(), person.organizationId(), theme));
    }
}
