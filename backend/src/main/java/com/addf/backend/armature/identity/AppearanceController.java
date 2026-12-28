package com.addf.backend.armature.identity;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /appearance/me}, the caller's theme (SPEC-INC-17). Only one's own; nobody reads or sets another person's.
 */
@PrimaryAdapter
@RestController
@Tag(name = "Appearance", description = "Your theme, on every device you sign in on")
class AppearanceController {

    static final String ME = "/appearance/me";

    /** What a request to set the theme holds. */
    record AppearanceRequest(String theme) {
    }

    private final Appearances appearances;
    private final ThemeCatalog catalog;

    AppearanceController(Appearances appearances, ThemeCatalog catalog) {
        this.appearances = appearances;
        this.catalog = catalog;
    }

    @Operation(summary = "Read your appearance", description = "theme: the theme you chose, absent until you choose "
            + "one. themes: every theme there is, the default first.")
    @GetMapping(path = ME, produces = MediaType.APPLICATION_JSON_VALUE)
    Map<String, Object> read(Actor actor) {
        return representation(appearances.of(actor));
    }

    @Operation(summary = "Set your appearance", description = "theme: one of the themes the appearance lists, such "
            + "as armature-dark or cosmic.")
    @PutMapping(path = ME, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    Map<String, Object> set(Actor actor, @RequestBody AppearanceRequest request) {
        return representation(Optional.of(appearances.set(actor, request.theme())));
    }

    private Map<String, Object> representation(Optional<Appearance> appearance) {
        Map<String, Object> shown = new LinkedHashMap<>();
        shown.put("id", "me");
        shown.put("href", ME);
        shown.put("@type", "Appearance");
        appearance.ifPresent(chosen -> shown.put("theme", chosen.theme()));
        shown.put("themes", catalog.ids());
        shown.put("_links", Map.of("self", Map.of("href", ME)));
        return shown;
    }
}
