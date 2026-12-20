package com.addf.backend.armature.identity.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * What every {@link IdentityStore} adapter must do. Each adapter's test supplies a store that has
 * the Default organization and nothing else of what these tests add.
 */
public abstract class IdentityStoreContract {

    private IdentityStore store;

    protected abstract IdentityStore newStore();

    @BeforeEach
    void freshStore() {
        store = newStore();
    }

    @Test
    void theDefaultOrganizationIsThereFromTheStart() {
        assertThat(store.organization("default")).hasValue(Organization.DEFAULT);
    }

    @Test
    void aSavedUserIsFoundByIdAndByEmailInAnyCase() {
        UserAccount dana = user("dana@example.com", "default");
        store.save(dana);
        assertThat(store.userById(dana.id())).hasValue(dana);
        assertThat(store.userByEmail("Dana@Example.COM")).hasValue(dana);
        assertThat(store.userByEmail("nobody@example.com")).isEmpty();
    }

    @Test
    void savingAgainReplacesTheUser() {
        UserAccount dana = user("dana@example.com", "default");
        store.save(dana);
        UserAccount disabled = new UserAccount(dana.id(), "default", dana.email(), "Dana R.", dana.passwordHash(), false);
        store.save(disabled);
        assertThat(store.userById(dana.id())).hasValue(disabled);
    }

    @Test
    void anOrganizationsUsersAreListedByEmail() {
        Organization initech = new Organization("initech-" + UUID.randomUUID(), "Initech");
        store.save(initech);
        UserAccount zoe = user("zoe-" + initech.id() + "@example.com", initech.id());
        UserAccount adam = user("Adam-" + initech.id() + "@example.com", initech.id());
        store.save(zoe);
        store.save(adam);
        store.save(user("someone-" + initech.id() + "@example.com", "default"));

        assertThat(store.usersInOrganization(initech.id())).containsExactly(adam, zoe);
        assertThat(store.usersInOrganization("no-such-organization")).isEmpty();
    }

    @Test
    void organizationsAreSavedAndRenamed() {
        store.save(new Organization("initech", "Initech"));
        store.save(new Organization("initech", "Initech Ltd"));
        assertThat(store.organization("initech")).hasValue(new Organization("initech", "Initech Ltd"));
    }

    @Test
    void aUserNeedsAnExistingOrganization() {
        assertThatThrownBy(() -> store.save(user("erin@example.com", "no-such-organization")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void twoUsersCannotShareAnEmail() {
        store.save(user("frank@example.com", "default"));
        assertThatThrownBy(() -> store.save(user("FRANK@example.com", "default")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static UserAccount user(String email, String organizationId) {
        return new UserAccount(UUID.randomUUID().toString(), organizationId, email, "Someone", "{noop}x", true);
    }
}
