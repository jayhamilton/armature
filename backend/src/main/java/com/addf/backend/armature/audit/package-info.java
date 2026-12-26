/**
 * The audit trail (SPEC-INC-10, 10a): who did what, when, for which organization, and whether it was allowed. Every
 * change a person or a peer agent asks for through the API is recorded with its outcome, as is every refusal, every
 * sign in, and every failed sign in. Reads that succeed are not. People with {@code audit:read} in an organization read
 * its trail at {@code /auditEvent}; nobody can change or remove an entry through the API. {@code audit.internal} holds
 * the storage adapters.
 */
@ApplicationModule(displayName = "Audit", allowedDependencies = { "identity", "patterns", "problem", "tmf" })
package com.addf.backend.armature.audit;

import org.springframework.modulith.ApplicationModule;
