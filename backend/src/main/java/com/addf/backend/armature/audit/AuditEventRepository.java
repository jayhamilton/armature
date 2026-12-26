package com.addf.backend.armature.audit;

import java.util.List;
import java.util.Optional;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/**
 * Where the audit trail is kept: in memory by default (the newest entries only), PostgreSQL on the {@code postgres}
 * profile. Append only: there is no update and no delete.
 *
 * <h2>Pattern</h2>
 * Adapter, from the domain's side: this is the port.
 *
 * <h2>Principle</h2>
 * Liskov substitution: both adapters pass {@code AuditEventRepositoryContract}.
 *
 * <h2>Why here</h2>
 * An audit trail is only worth having if it outlives a restart; the demo runs without a database.
 *
 * <h2>How to extend</h2>
 * Implement this interface as a {@code @SecondaryAdapter} (a log shipper, a SIEM) and extend the contract test.
 *
 * <h2>See also</h2>
 * {@code docs/patterns/adapter.md}, {@code docs/security/audit.md}.
 */
@SecondaryPort
@DesignPattern(pattern = Pattern.ADAPTER, role = "Target", doc = "docs/patterns/adapter.md")
@SolidPrinciple(value = Principle.LISKOV_SUBSTITUTION, note = "Every adapter passes AuditEventRepositoryContract.")
public interface AuditEventRepository {

    void append(AuditEvent event);

    Optional<AuditEvent> findById(String id);

    /**
     * The newest entries first, at most {@code max}.
     *
     * @param organizationId one organization's entries, or null for every entry (a Platform Admin's view)
     */
    List<AuditEvent> newest(String organizationId, int max);
}
