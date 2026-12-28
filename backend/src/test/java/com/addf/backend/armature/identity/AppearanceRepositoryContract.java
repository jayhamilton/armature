package com.addf.backend.armature.identity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * What every {@link AppearanceRepository} adapter must do. Each adapter's test extends this class and supplies a fresh,
 * empty repository.
 */
public abstract class AppearanceRepositoryContract {

    private AppearanceRepository repository;

    protected abstract AppearanceRepository newRepository();

    @BeforeEach
    void freshRepository() {
        repository = newRepository();
    }

    @Test
    void anAppearanceIsKeptPerPersonAndASaveReplacesIt() {
        assertThat(repository.findByOwner("alice")).isEmpty();
        repository.save(new Appearance("alice", "org-1", "cosmic"));
        assertThat(repository.findByOwner("alice").orElseThrow().theme()).isEqualTo("cosmic");

        repository.save(new Appearance("alice", "org-1", "corporate"));
        assertThat(repository.findByOwner("alice").orElseThrow().theme()).isEqualTo("corporate");
        assertThat(repository.findByOwner("bob")).isEmpty();
    }
}
