package com.addf.backend.armature.demo;

import java.io.IOException;
import java.io.UncheckedIOException;

import com.addf.backend.armature.capability.Capability;
import com.addf.backend.armature.capability.CapabilityFolder;
import com.addf.backend.armature.capability.CapabilityRegistry;
import com.addf.backend.armature.capability.ManifestValidator;
import com.addf.backend.armature.capability.SemanticVersion;
import com.addf.backend.armature.problem.ProblemException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Registers the demo's four services as capabilities (SPEC-INC-06, 06b): each folder in
 * {@code capabilities/} (copied to {@code classpath:capabilities/} by the build) holds a manifest and its help
 * pages. They are registered as the platform when the application has started, before the demo users are
 * made, so the <em>Customer services</em> board is built from their data views. A capability already
 * registered (kept in PostgreSQL) is upgraded when its folder has a newer version, and otherwise left as it
 * is, so an administrator's disabling outlives a restart.
 */
@Component
@ConditionalOnBooleanProperty(name = "armature.demo.enabled", matchIfMissing = true)
class DemoCapabilities {

    private static final Logger log = LoggerFactory.getLogger(DemoCapabilities.class);
    static final String FOLDERS = "classpath*:capabilities/*/manifest.json";

    private final CapabilityRegistry registry;
    private final JsonMapper json;

    DemoCapabilities(CapabilityRegistry registry, JsonMapper json) {
        this.registry = registry;
        this.json = json;
    }

    @EventListener(ApplicationStartedEvent.class)
    void register() {
        Resource[] manifests;
        try {
            manifests = new PathMatchingResourcePatternResolver().getResources(FOLDERS);
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
        for (Resource manifest : manifests) {
            JsonNode document = CapabilityFolder.read(manifest, json);
            String id = document.path("id").asString();
            if (ManifestValidator.isShort(document)) {
                installShort(id, document);
                continue;
            }
            registry.find(id).ifPresentOrElse(registered -> upgrade(registered, document),
                    () -> registry.install(document, true));
        }
        log.info("Demo capabilities registered: {}", registry.capabilities().stream().map(Capability::id).toList());
    }

    /**
     * A short manifest is expanded from its MCP server (SPEC-INC-07, 07a), which must answer now. The demo's own
     * server answers once the web server is up; where there is none (tests without a real port) it is skipped, so
     * the rest of the demo starts as before. One already registered is left as it is.
     */
    private void installShort(String id, JsonNode document) {
        if (registry.find(id).isPresent()) {
            return;
        }
        try {
            registry.install(document, true);
        } catch (ProblemException unreachable) {
            log.info("Demo capability {} not registered: {}", id, unreachable.detail());
        }
    }

    private void upgrade(Capability registered, JsonNode document) {
        SemanticVersion folder = SemanticVersion.parse(document.path("version").asString()).orElse(null);
        SemanticVersion current = SemanticVersion.parse(registered.manifest().version()).orElse(null);
        if (folder != null && current != null && folder.compareTo(current) > 0) {
            registry.upgradeAsPlatform(registered.id(), document, true);
        }
    }
}
