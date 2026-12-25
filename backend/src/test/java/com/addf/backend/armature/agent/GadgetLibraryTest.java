package com.addf.backend.armature.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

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
        GadgetLibrary library = new GadgetLibrary(json, new StaticListableBeanFactory().getBeanProvider(GadgetTypeProvider.class));
        assertThat(library.entries()).hasSize(11).allSatisfy(entry -> assertThat(entry.semanticTypes()).isNotEmpty());
        assertThat(library.entry("NumberCardComponent").orElseThrow().semanticTypes()).containsExactly("kpi");
    }

    @Test
    void aContributedTypeIsItsBaseWithItsOwnNameAndDefaults() {
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        beans.addBean("weather", (GadgetTypeProvider) () -> List.of(new GadgetTypeContribution("WeatherGadget",
                "StatisticComponent", "Weather", null, "Today's weather.", List.of("kpi"), null,
                Map.of("statLabel", "Main office"), Map.of("@type", "StaticJsonSource", "value", Map.of("value", "Sunny")),
                "weather", "capabilities/weather-weather")));
        GadgetLibrary library = new GadgetLibrary(json, beans.getBeanProvider(GadgetTypeProvider.class));

        assertThat(library.entries()).hasSize(12);
        assertThat(library.componentType("WeatherGadget")).isEqualTo("StatisticComponent");
        assertThat(library.componentType("TableComponent")).isEqualTo("TableComponent");
        assertThat(library.isBuiltIn("WeatherGadget")).isFalse();
        GadgetLibraryEntry entry = library.entry("WeatherGadget").orElseThrow();
        assertThat(entry.type()).isEqualTo("WeatherGadget");
        assertThat(entry.capability()).isEqualTo("weather");
        assertThat(entry.title()).isEqualTo("Weather");
        Map<String, Object> properties = library.newGadget("WeatherGadget", null, Map.of());
        assertThat(properties).containsKey("dataSource");
        assertThat(((Map<?, ?>) properties.get("gadget")).get("componentType")).isEqualTo("StatisticComponent");
        assertThat(library.catalog()).contains("WeatherGadget (kpi): Today's weather.");
    }
}
