package com.addf.backend.armature.audit;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.addf.backend.armature.audit.AuditEvent.Outcome;
import com.addf.backend.armature.identity.AccessPolicy;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Permission;
import com.addf.backend.armature.identity.ProtectedResource;
import com.addf.backend.armature.identity.Scope;
import com.addf.backend.armature.problem.NotPermittedException;
import com.addf.backend.armature.problem.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Records entries and reads them back for those who may. Recording never fails the request it records: a store that
 * cannot take the entry is logged, and the request goes on (decision 2 of SPEC-INC-10).
 */
@Service
public class AuditTrail {

    /** How many of an organization's newest entries the API reads (the rest stay in the store). */
    static final int READ_WINDOW = 5_000;

    /** The attributes of an entry's representation, for {@code fields}, filtering, and sorting. */
    static final Set<String> ATTRIBUTES = Set.of("id", "href", "@type", "occurredAt", "organization", "actor", "peer",
            "action", "outcome", "resource", "detail");

    private static final Logger log = LoggerFactory.getLogger(AuditTrail.class);

    private final AuditEventRepository events;
    private final AccessPolicy access;
    private final Clock clock;

    @Autowired
    public AuditTrail(AuditEventRepository events, AccessPolicy access) {
        this(events, access, Clock.systemUTC());
    }

    AuditTrail(AuditEventRepository events, AccessPolicy access, Clock clock) {
        this.events = events;
        this.access = access;
        this.clock = clock;
    }

    /** Adds an entry, stamped now with a new id. */
    public void record(String organizationId, String actorId, String actorName, String peer, String action,
            Outcome outcome, String resourceType, String resourceId, String detail) {
        AuditEvent event = new AuditEvent(UUID.randomUUID().toString(), clock.instant(), organizationId, actorId,
                actorName, peer, action, outcome, resourceType, resourceId, detail);
        try {
            events.append(event);
        } catch (RuntimeException failure) {
            log.error("Could not record audit entry {} {} for {}", action, outcome.code(), actorId, failure);
        }
    }

    /** The entries {@code actor} may read, newest first: their organization's, or every one for a Platform Admin. */
    public List<Map<String, Object>> readable(Actor actor) {
        return events.newest(scopeOf(actor), READ_WINDOW).stream().map(AuditTrail::representation).toList();
    }

    public Map<String, Object> read(Actor actor, String id) {
        String scope = scopeOf(actor);
        return events.findById(id)
                .filter(event -> scope == null || scope.equals(event.organizationId()))
                .map(AuditTrail::representation)
                .orElseThrow(() -> new ResourceNotFoundException("AuditEvent", id));
    }

    /** The organization whose trail {@code actor} reads, null for all of them, or a refusal. */
    private String scopeOf(Actor actor) {
        if (!access.peerGrants(actor, Permission.AUDIT_READ)) {
            throw refused();
        }
        boolean platformWide = actor.roles().stream()
                .anyMatch(role -> role.scope() == Scope.PLATFORM && role.grants(Permission.AUDIT_READ));
        if (platformWide) {
            return null;
        }
        ProtectedResource trail = new ProtectedResource("AuditTrail", actor.organizationId(), actor.organizationId(),
                null, null);
        if (!access.permits(actor, Permission.AUDIT_READ, trail)) {
            throw refused();
        }
        return actor.organizationId();
    }

    private static NotPermittedException refused() {
        return new NotPermittedException("Reading the audit trail needs the 'audit:read' permission in your "
                + "organization, which you do not have. Ask an admin of your organization for it.");
    }

    static String href(String id) {
        return "/auditEvent/" + id;
    }

    static Map<String, Object> representation(AuditEvent event) {
        Map<String, Object> shown = new LinkedHashMap<>();
        shown.put("id", event.id());
        shown.put("href", href(event.id()));
        shown.put("@type", "AuditEvent");
        shown.put("occurredAt", event.occurredAt().toString());
        shown.put("organization", event.organizationId());
        Map<String, Object> actor = new LinkedHashMap<>();
        actor.put("id", event.actorId());
        actor.put("name", event.actorName());
        shown.put("actor", actor);
        shown.put("peer", event.peer());
        shown.put("action", event.action());
        shown.put("outcome", event.outcome().code());
        Map<String, Object> resource = new LinkedHashMap<>();
        resource.put("type", event.resourceType());
        resource.put("id", event.resourceId());
        shown.put("resource", resource);
        shown.put("detail", event.detail());
        shown.put("_links", Map.of("self", Map.of("href", href(event.id()))));
        return shown;
    }
}
