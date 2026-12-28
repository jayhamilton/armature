package com.addf.backend.armature.identity;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The themes a person can choose (SPEC-INC-17), read from {@code themes/themes.json} on the classpath: a copy of
 * {@code contracts/themes/themes.json}, which the web hosts read too. {@code ThemeCatalogTest} fails when the two
 * differ. The backend needs only the ids, to refuse a theme no host can draw.
 */
@Component
public class ThemeCatalog {

    private static final String CATALOG = "/themes/themes.json";

    private final List<String> ids;

    public ThemeCatalog() {
        try (InputStream in = ThemeCatalog.class.getResourceAsStream(CATALOG)) {
            if (in == null) {
                throw new IllegalStateException(CATALOG + " is missing from the classpath");
            }
            JsonNode themes = JsonMapper.builder().build().readTree(in).get("themes");
            List<String> found = new ArrayList<>();
            themes.forEach(theme -> found.add(theme.get("id").asString()));
            this.ids = List.copyOf(found);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Every theme's id, the default first. */
    public List<String> ids() {
        return ids;
    }

    public boolean has(String id) {
        return id != null && ids.contains(id);
    }
}
