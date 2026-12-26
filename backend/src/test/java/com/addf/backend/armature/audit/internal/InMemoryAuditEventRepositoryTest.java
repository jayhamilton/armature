package com.addf.backend.armature.audit.internal;

import com.addf.backend.armature.audit.AuditEventRepository;
import com.addf.backend.armature.audit.AuditEventRepositoryContract;

/** The in memory adapter passes the audit repository contract. */
class InMemoryAuditEventRepositoryTest extends AuditEventRepositoryContract {

    @Override
    protected AuditEventRepository newRepository() {
        return new InMemoryAuditEventRepository();
    }
}
