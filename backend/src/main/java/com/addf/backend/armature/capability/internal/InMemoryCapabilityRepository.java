package com.addf.backend.armature.capability.internal;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import com.addf.backend.armature.capability.Capability;
import com.addf.backend.armature.capability.CapabilityChangedException;
import com.addf.backend.armature.capability.CapabilityRepository;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

/** Capabilities in memory, the zero setup default. */
@SecondaryAdapter
@Repository
@Profile("!postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class InMemoryCapabilityRepository implements CapabilityRepository {

    private final Map<String, Capability> capabilities = new TreeMap<>();

    @Override
    public synchronized Optional<Capability> findById(String id) {
        return Optional.ofNullable(capabilities.get(id));
    }

    @Override
    public synchronized List<Capability> findAll() {
        return capabilities.values().stream().sorted(Comparator.comparing(Capability::id)).toList();
    }

    @Override
    public synchronized Capability save(Capability capability) {
        Capability stored = capabilities.get(capability.id());
        boolean insert = capability.version() == 1 && stored == null;
        boolean update = stored != null && stored.version() == capability.version() - 1;
        if (!insert && !update) {
            throw new CapabilityChangedException(capability.id());
        }
        capabilities.put(capability.id(), capability);
        return capability;
    }

    @Override
    public synchronized void delete(String id) {
        capabilities.remove(id);
    }
}
