package com.addf.backend.armature.audit.internal;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.addf.backend.armature.audit.AuditEvent;
import com.addf.backend.armature.audit.AuditEventRepository;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

/** The audit trail in memory: the newest {@value #KEPT} entries, for the demo and tests. */
@SecondaryAdapter
@Repository
@Profile("!postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class InMemoryAuditEventRepository implements AuditEventRepository {

    static final int KEPT = 10_000;

    /** Newest first. */
    private final Deque<AuditEvent> entries = new ArrayDeque<>();

    @Override
    public synchronized void append(AuditEvent event) {
        entries.addFirst(event);
        while (entries.size() > KEPT) {
            entries.removeLast();
        }
    }

    @Override
    public synchronized Optional<AuditEvent> findById(String id) {
        return entries.stream().filter(entry -> entry.id().equals(id)).findFirst();
    }

    @Override
    public synchronized List<AuditEvent> newest(String organizationId, int max) {
        return entries.stream()
                .filter(entry -> organizationId == null || Objects.equals(organizationId, entry.organizationId()))
                .limit(max)
                .toList();
    }
}
