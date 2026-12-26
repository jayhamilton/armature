package com.addf.backend.armature.audit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import com.addf.backend.armature.audit.AuditEvent.Outcome;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * What every {@link AuditEventRepository} adapter must do. Each adapter's test extends this class and supplies a
 * fresh, empty repository.
 */
public abstract class AuditEventRepositoryContract {

    private static final Instant NOW = Instant.parse("2026-12-26T12:00:00Z");

    private AuditEventRepository repository;

    protected abstract AuditEventRepository newRepository();

    @BeforeEach
    void freshRepository() {
        repository = newRepository();
    }

    @Test
    void anEntryLoadsAsItWasAppended() {
        AuditEvent entry = new AuditEvent("one", NOW, "default", "u-alice", "Alice", "armature-peer-demo",
                "board.lock", Outcome.SUCCEEDED, "board", "b-1", "POST /board/b-1/lock answered 200");
        repository.append(entry);
        assertThat(repository.findById("one")).contains(entry);
        assertThat(repository.findById("two")).isEmpty();
    }

    @Test
    void entriesComeNewestFirstPerOrganizationOrAll() {
        repository.append(entry("a", "default", NOW));
        repository.append(entry("b", "globex", NOW.plusSeconds(1)));
        repository.append(entry("c", "default", NOW.plusSeconds(2)));
        repository.append(entry("d", null, NOW.plusSeconds(3)));

        assertThat(repository.newest("default", 10)).extracting(AuditEvent::id).containsExactly("c", "a");
        assertThat(repository.newest("globex", 10)).extracting(AuditEvent::id).containsExactly("b");
        assertThat(repository.newest(null, 10)).extracting(AuditEvent::id).containsExactly("d", "c", "b", "a");
        assertThat(repository.newest(null, 2)).extracting(AuditEvent::id).containsExactly("d", "c");
    }

    private static AuditEvent entry(String id, String organization, Instant at) {
        return new AuditEvent(id, at, organization, null, null, null, "auditEvent.read", Outcome.REFUSED, null, null,
                null);
    }
}
