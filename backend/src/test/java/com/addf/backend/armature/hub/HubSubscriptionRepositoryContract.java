package com.addf.backend.armature.hub;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * What every {@link HubSubscriptionRepository} adapter must do. Each adapter's test extends this class and supplies a
 * fresh, empty repository.
 */
public abstract class HubSubscriptionRepositoryContract {

    private static final Instant NOW = Instant.parse("2026-12-26T12:00:00Z");

    private HubSubscriptionRepository repository;

    protected abstract HubSubscriptionRepository newRepository();

    @BeforeEach
    void freshRepository() {
        repository = newRepository();
    }

    @Test
    void aSubscriptionLoadsWithItsTypesAndLastDelivery() {
        HubSubscription made = repository.save(subscription("one", "alice", Set.of("dev.armature.board.locked",
                "dev.armature.board.published"), NOW));
        HubSubscription.Delivery delivery = new HubSubscription.Delivery("e-1", "dev.armature.board.locked",
                NOW.plusSeconds(5), 503, 3);
        repository.save(made.delivered(delivery));

        HubSubscription loaded = repository.findById("one").orElseThrow();
        assertThat(loaded.eventTypes()).containsExactlyInAnyOrder("dev.armature.board.locked",
                "dev.armature.board.published");
        assertThat(loaded.secret()).isEqualTo("whsec_one");
        assertThat(loaded.lastDelivery()).isEqualTo(delivery);
        assertThat(loaded.creationDate()).isEqualTo(NOW);
    }

    @Test
    void findWantingMatchesWholeTypesAndSubscriptionsToEverything() {
        repository.save(subscription("locked", "alice", Set.of("dev.armature.board.locked"), NOW));
        repository.save(subscription("unlocked", "alice", Set.of("dev.armature.board.unlocked"), NOW.plusSeconds(1)));
        repository.save(subscription("everything", "bob", Set.of(), NOW.plusSeconds(2)));

        assertThat(repository.findWanting("dev.armature.board.locked")).extracting(HubSubscription::id)
                .containsExactlyInAnyOrder("locked", "everything");
        assertThat(repository.findWanting("dev.armature.board.unlock")).extracting(HubSubscription::id)
                .containsExactly("everything");
    }

    @Test
    void ownersSeeTheirOwnOldestFirstAndDeleteRemoves() {
        repository.save(subscription("second", "alice", Set.of(), NOW.plusSeconds(1)));
        repository.save(subscription("first", "alice", Set.of(), NOW));
        repository.save(subscription("bobs", "bob", Set.of(), NOW));

        assertThat(repository.findByOwner("org-1", "alice")).extracting(HubSubscription::id)
                .containsExactly("first", "second");
        repository.delete("first");
        assertThat(repository.findById("first")).isEmpty();
        assertThat(repository.findByOwner("org-1", "alice")).extracting(HubSubscription::id).containsExactly("second");
    }

    private static HubSubscription subscription(String id, String owner, Set<String> types, Instant at) {
        return new HubSubscription(id, "org-1", owner, "https://subscriber.example.com/" + id, types, "whsec_" + id,
                at, null);
    }
}
