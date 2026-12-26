package com.addf.backend.armature.model;

import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.health.contributor.Status;

/**
 * {@code modelChain} in {@code /actuator/health} (SPEC-INC-10, 10d, decision 8): {@code DEGRADED} when more than
 * {@value #THRESHOLD_PERCENT}% of the recent turns fell back, so an operator learns that the fallback has become the
 * normal way, perhaps to a paid provider, while the assistant keeps answering. {@code DEGRADED} answers 200.
 */
public class ModelChainHealthIndicator implements HealthIndicator {

    /** The status for a chain that works only by falling back too often. */
    public static final Status DEGRADED = new Status("DEGRADED", "The model chain falls back on too many turns");

    static final int THRESHOLD_PERCENT = 10;

    private final FallbackChatModel chain;
    private final ModelMetrics metrics;

    public ModelChainHealthIndicator(FallbackChatModel chain, ModelMetrics metrics) {
        this.chain = chain;
        this.metrics = metrics;
    }

    @Override
    public Health health() {
        double rate = metrics.fallbackRate();
        Health.Builder health = rate * 100 > THRESHOLD_PERCENT ? Health.status(DEGRADED) : Health.up();
        return health.withDetail("chain", chain.chain()).withDetail("recentTurns", metrics.turns())
                .withDetail("fallbackRate", rate).build();
    }
}
