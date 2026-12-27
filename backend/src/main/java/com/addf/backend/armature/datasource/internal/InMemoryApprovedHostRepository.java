package com.addf.backend.armature.datasource.internal;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.addf.backend.armature.datasource.ApprovedHost;
import com.addf.backend.armature.datasource.ApprovedHostRepository;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

/** Approved hosts in memory, the zero setup default. */
@SecondaryAdapter
@Repository
@Profile("!postgres")
class InMemoryApprovedHostRepository implements ApprovedHostRepository {

    private record Key(String organizationId, String host) {
    }

    private final Map<Key, ApprovedHost> approvals = new ConcurrentHashMap<>();

    @Override
    public Optional<ApprovedHost> find(String organizationId, String host) {
        return Optional.ofNullable(approvals.get(new Key(organizationId, host)));
    }

    @Override
    public List<ApprovedHost> findByOrganization(String organizationId) {
        return approvals.values().stream().filter(approval -> approval.organizationId().equals(organizationId))
                .sorted(Comparator.comparing(ApprovedHost::host)).toList();
    }

    @Override
    public void save(ApprovedHost approval) {
        approvals.putIfAbsent(new Key(approval.organizationId(), approval.host()), approval);
    }

    @Override
    public void delete(String organizationId, String host) {
        approvals.remove(new Key(organizationId, host));
    }
}
