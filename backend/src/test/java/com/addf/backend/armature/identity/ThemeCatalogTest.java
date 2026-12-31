package com.addf.backend.armature.identity;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

/** The backend's copy of the theme catalog is {@code contracts/themes/themes.json}, which the web hosts read too. */
class ThemeCatalogTest {

    @Test
    void theCopyOnTheClasspathIsTheContract() throws IOException {
        assertThat(Files.readString(Path.of("src/main/resources/themes/themes.json")))
                .as("copy contracts/themes/themes.json to backend/src/main/resources/themes/themes.json")
                .isEqualTo(Files.readString(Path.of("../contracts/themes/themes.json")));
    }

    @Test
    void itListsTheFiveThemesTheDefaultFirst() {
        ThemeCatalog catalog = new ThemeCatalog();
        assertThat(catalog.ids()).containsExactly("report", "armature-dark", "armature-light", "light", "corporate", "cosmic");
        assertThat(catalog.has("cosmic")).isTrue();
        assertThat(catalog.has("purple")).isFalse();
        assertThat(catalog.has(null)).isFalse();
    }
}
