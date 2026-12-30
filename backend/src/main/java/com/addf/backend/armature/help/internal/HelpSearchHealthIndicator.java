package com.addf.backend.armature.help.internal;

import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;

/**
 * {@code helpSearch} in {@code /actuator/health} (SPEC-INC-18, 18b): always up, since keywords answer with no model,
 * and says whether help is also searched by meaning ({@code hybrid}) or by keywords only, and why.
 */
class HelpSearchHealthIndicator implements HealthIndicator {

    private final SemanticRetriever semantic;

    HelpSearchHealthIndicator(SemanticRetriever semantic) {
        this.semantic = semantic;
    }

    @Override
    public Health health() {
        boolean hybrid = semantic.state() == SemanticRetriever.State.READY;
        Health.Builder health = Health.up().withDetail("search", hybrid ? "hybrid" : "keyword only")
                .withDetail("embeddingModel", semantic.modelName())
                .withDetail("state", semantic.state().name().toLowerCase());
        if (hybrid) {
            health.withDetail("passages", semantic.passages());
        } else if (!semantic.reason().isBlank()) {
            health.withDetail("reason", semantic.reason());
        }
        return health.build();
    }
}
