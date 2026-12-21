package com.addf.backend.armature.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

/**
 * The gadget library the assistant composes from (INC-03b) is the hosts' own, and both hosts carry the
 * same copy, so a gadget the assistant proposes renders in either.
 */
class GadgetLibraryTest {

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void bothHostsCarryTheSameLibrary() throws Exception {
        assertThat(json.readTree(Files.readString(Path.of("../web/hosts/angular/src/assets/api/library.json"))))
                .isEqualTo(json.readTree(Files.readString(Path.of("../web/hosts/react/public/assets/api/library.json"))));
    }

    @Test
    void everyGadgetTypeSaysWhatItShows() {
        GadgetLibrary library = new GadgetLibrary(json);
        assertThat(library.entries()).hasSize(11).allSatisfy(entry -> assertThat(entry.semanticTypes()).isNotEmpty());
        assertThat(library.entry("NumberCardComponent").orElseThrow().semanticTypes()).containsExactly("kpi");
    }
}
