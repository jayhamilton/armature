package com.addf.backend.armature.datasource;

import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Which hosts Armature may send a request to (SPEC-INC-04, decision 3; SPEC-INC-14, 14c). There are two lists. Whoever
 * runs Armature lists hosts in {@code armature.datasource.allowed-hosts}, for everyone, and may name one inside their
 * own network. An organization's administrator approves hosts for that organization, on the public internet only. A
 * link local address is refused on both.
 */
@Component
public class ReachableHosts {

    private final List<String> configured;
    private final ApprovedHostRepository approvals;
    private final PublicAddresses addresses;

    ReachableHosts(@Value("${armature.datasource.allowed-hosts:}") List<String> allowedHosts,
            ApprovedHostRepository approvals, PublicAddresses addresses) {
        this.configured = allowedHosts.stream().map(host -> host.trim().toLowerCase(Locale.ROOT))
                .filter(host -> !host.isEmpty()).distinct().sorted().toList();
        this.approvals = approvals;
        this.addresses = addresses;
    }

    /** The hosts whoever runs Armature allows, for every organization. */
    List<String> configured() {
        return configured;
    }

    /**
     * Checked before every request and not only at approval, because what a name points at can change.
     *
     * @param organizationId whose request it is, or {@code null} for the platform's own, which has no approvals
     * @throws DataSourceInvalidException when the host may not be reached
     */
    void check(String organizationId, String host) {
        if (configured.contains(host)) {
            if (addresses.isLinkLocal(host)) {
                throw refused("the address's host '" + host + "' is link local, which Armature never reads.");
            }
            return;
        }
        if (organizationId == null || approvals.find(organizationId, host).isEmpty()) {
            throw refused("the address's host '" + host + "' is not one Armature may read. "
                    + (organizationId == null ? "" : "Someone who may define endpoints can approve it under Settings, "
                    + "Endpoints. ") + "Whoever runs Armature can list it in armature.datasource.allowed-hosts.");
        }
        if (!addresses.isPublic(host)) {
            throw refused("the address's host '" + host + "' is not found on the public internet. Only whoever runs "
                    + "Armature can allow a private one (armature.datasource.allowed-hosts).");
        }
    }

    private static DataSourceInvalidException refused(String reason) {
        return new DataSourceInvalidException(reason, "/endpoint/id");
    }
}
