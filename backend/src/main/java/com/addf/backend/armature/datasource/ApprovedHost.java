package com.addf.backend.armature.datasource;

import java.time.Instant;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * A host an organization's administrator let Armature read for that organization (SPEC-INC-14, 14c).
 *
 * @param host in lower case, without a scheme or port
 * @param approvedBy the user who approved it
 */
@ValueObject
public record ApprovedHost(String organizationId, String host, String approvedBy, Instant approvedAt) {
}
