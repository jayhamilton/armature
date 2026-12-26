package com.addf.backend.armature.hub;

import java.util.List;
import java.util.Optional;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/**
 * Where hub subscriptions are kept: in memory by default, PostgreSQL on the {@code postgres} profile.
 *
 * <h2>Pattern</h2>
 * Adapter, from the domain's side: this is the port.
 *
 * <h2>Principle</h2>
 * Liskov substitution: both adapters pass {@code HubSubscriptionRepositoryContract}.
 *
 * <h2>Why here</h2>
 * A subscriber expects its subscription to outlive a restart, as a TMF hub's does.
 *
 * <h2>How to extend</h2>
 * Implement this interface as a {@code @SecondaryAdapter} and extend the contract test.
 *
 * <h2>See also</h2>
 * {@code docs/patterns/adapter.md}.
 */
@SecondaryPort
@DesignPattern(pattern = Pattern.ADAPTER, role = "Target", doc = "docs/patterns/adapter.md")
@SolidPrinciple(value = Principle.LISKOV_SUBSTITUTION, note = "Every adapter passes HubSubscriptionRepositoryContract.")
public interface HubSubscriptionRepository {

    Optional<HubSubscription> findById(String id);

    /** One person's subscriptions in one organization, oldest first. */
    List<HubSubscription> findByOwner(String organizationId, String ownerId);

    /** Every subscription that asked for this type, or for every type. */
    List<HubSubscription> findWanting(String type);

    /** Inserts a new subscription, or replaces the one with its id. */
    HubSubscription save(HubSubscription subscription);

    void delete(String id);
}
