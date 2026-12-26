package com.addf.backend.armature.hub.internal;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.addf.backend.armature.hub.HubSubscription;
import com.addf.backend.armature.hub.HubSubscriptionRepository;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

/** Hub subscriptions in memory, the zero setup default. */
@SecondaryAdapter
@Repository
@Profile("!postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class InMemoryHubSubscriptionRepository implements HubSubscriptionRepository {

    private final Map<String, HubSubscription> subscriptions = new LinkedHashMap<>();

    @Override
    public synchronized Optional<HubSubscription> findById(String id) {
        return Optional.ofNullable(subscriptions.get(id));
    }

    @Override
    public synchronized List<HubSubscription> findByOwner(String organizationId, String ownerId) {
        return subscriptions.values().stream()
                .filter(found -> found.organizationId().equals(organizationId) && found.ownerId().equals(ownerId))
                .sorted(Comparator.comparing(HubSubscription::creationDate)).toList();
    }

    @Override
    public synchronized List<HubSubscription> findWanting(String type) {
        return subscriptions.values().stream().filter(found -> found.wants(type)).toList();
    }

    @Override
    public synchronized HubSubscription save(HubSubscription subscription) {
        subscriptions.put(subscription.id(), subscription);
        return subscription;
    }

    @Override
    public synchronized void delete(String id) {
        subscriptions.remove(id);
    }
}
