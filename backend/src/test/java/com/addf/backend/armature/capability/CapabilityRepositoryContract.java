package com.addf.backend.armature.capability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * What every {@link CapabilityRepository} adapter must do. Each adapter's test extends this class and supplies
 * the repository. It need not be empty: the demo's capabilities may be in it, so each test uses ids of its own.
 */
public abstract class CapabilityRepositoryContract {

    private static final Instant NOW = Instant.parse("2026-12-25T12:00:00Z");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private CapabilityRepository repository;
    private String id;

    protected abstract CapabilityRepository newRepository();

    @BeforeEach
    void freshRepository() {
        repository = newRepository();
        id = "weather-" + UUID.randomUUID().toString().substring(0, 8);
    }

    @Test
    void aCapabilityLoadsWithItsManifestStateFailureAndSettings() {
        Capability saved = repository.save(capability(id, "1.0.0"));
        Capability failed = repository.save(saved.failed(new CapabilityState.Failed(),
                new CapabilityFailure("data-source-unavailable", "The data source did not answer", "Timed out."),
                NOW.plusSeconds(1)));
        Capability configured = repository.save(failed.configured(Map.of("weather.units", "metric"), NOW.plusSeconds(2)));

        Capability loaded = repository.findById(id).orElseThrow();
        assertThat(loaded.state().name()).isEqualTo("FAILED");
        assertThat(loaded.failure()).isEqualTo(configured.failure());
        assertThat(loaded.configuration()).containsEntry("weather.units", "metric");
        assertThat(loaded.manifest()).isEqualTo(configured.manifest());
        assertThat(loaded.document()).isEqualTo(configured.document());
        assertThat(loaded.version()).isEqualTo(3);
        assertThat(repository.findAll()).extracting(Capability::id).contains(id);
    }

    @Test
    void savesCompareAndSetOnTheVersion() {
        Capability saved = repository.save(capability(id, "1.0.0"));
        Capability changed = repository.save(saved.transitioned(new CapabilityState.Active(), NOW.plusSeconds(1)));

        assertThatThrownBy(() -> repository.save(saved.transitioned(new CapabilityState.Disabled(), NOW.plusSeconds(2))))
                .isInstanceOf(CapabilityChangedException.class);
        assertThatThrownBy(() -> repository.save(capability(id, "2.0.0")))
                .isInstanceOf(CapabilityChangedException.class);
        assertThat(repository.findById(id)).contains(changed);
    }

    @Test
    void anUpgradeKeepsSettingsAndDeletingForgets() {
        Capability first = capability(id, "1.0.0");
        Capability saved = repository.save(new Capability(first.id(), first.manifest(), first.document(), first.state(),
                null, Map.of("weather.units", "metric"), 1, NOW, NOW));
        Capability newer = capability(id, "1.1.0");
        Capability upgraded = repository.save(saved.upgraded(newer.manifest(), newer.document(),
                new CapabilityState.Inactive(), NOW.plusSeconds(1)));
        assertThat(repository.findById(id).orElseThrow().manifest().version()).isEqualTo("1.1.0");
        assertThat(upgraded.configuration()).containsEntry("weather.units", "metric");

        repository.delete(id);
        assertThat(repository.findById(id)).isEmpty();
        assertThat(repository.findAll()).extracting(Capability::id).doesNotContain(id);
    }

    private static Capability capability(String id, String version) {
        JsonNode document = JSON.readTree("""
                {"@type":"CapabilityManifest","id":"%s","publisher":"example","version":"%s","displayName":"Weather",
                 "engines":{"armature":"^1.0.0"},"activationEvents":["onAsk:weather"],
                 "contributes":{"help":[{"slug":"weather","title":"Weather","markdown":"# Weather"}]}}""".formatted(id, version));
        return Capability.discovered(JSON.treeToValue(document, CapabilityManifest.class), document,
                new CapabilityState.Inactive(), NOW);
    }
}
