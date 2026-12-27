package com.addf.backend.armature.datasource;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import com.addf.backend.armature.problem.ResourceNotFoundException;
import org.springframework.stereotype.Service;

/** Approves hosts for the actor's organization, and takes approvals back (SPEC-INC-14, 14c). */
@Service
public class ApprovedHostService {

    private static final Pattern HOST = Pattern.compile("[a-z0-9]([a-z0-9.-]{0,251}[a-z0-9])?");

    private final ApprovedHostRepository approvals;
    private final ReachableHosts reachable;
    private final PublicAddresses addresses;
    private final EndpointAccess access;
    private final Clock clock = Clock.systemUTC();

    ApprovedHostService(ApprovedHostRepository approvals, ReachableHosts reachable, PublicAddresses addresses,
            EndpointAccess access) {
        this.approvals = approvals;
        this.reachable = reachable;
        this.addresses = addresses;
        this.access = access;
    }

    /** The hosts allowed for every organization, which nobody can change on screen. */
    public List<String> configured(Actor actor) {
        access.requireManage(actor);
        return reachable.configured();
    }

    public List<ApprovedHost> approvals(Actor actor) {
        access.requireManage(actor);
        return approvals.findByOrganization(actor.organizationId()).stream()
                .filter(approval -> !reachable.configured().contains(approval.host())).toList();
    }

    public ApprovedHost approve(Actor actor, String written) {
        access.requireManage(actor);
        String host = written == null ? "" : written.strip().toLowerCase(Locale.ROOT);
        if (!HOST.matcher(host).matches()) {
            throw refused("a host is a name such as api.example.com, without https:// or a path.");
        }
        if (!addresses.isPublic(host)) {
            throw refused("'" + host + "' is not found on the public internet. Only whoever runs Armature can allow a "
                    + "private host (armature.datasource.allowed-hosts).");
        }
        approvals.save(new ApprovedHost(actor.organizationId(), host, actor.userId(), clock.instant()));
        return approvals.find(actor.organizationId(), host).orElseThrow(() -> new ResourceNotFoundException("approved host", host));
    }

    /** Endpoints on the host stay, and say why they are not read. */
    public void withdraw(Actor actor, String host) {
        access.requireManage(actor);
        if (approvals.find(actor.organizationId(), host).isEmpty()) {
            throw new ResourceNotFoundException("approved host", host);
        }
        approvals.delete(actor.organizationId(), host);
    }

    private static InvalidRequestException refused(String reason) {
        return new InvalidRequestException(List.of(new FieldProblem("/host", reason)));
    }
}
