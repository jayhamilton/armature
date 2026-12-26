package com.addf.backend.armature.channel.internal;

import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.addf.backend.armature.channel.Digest;
import com.addf.backend.armature.channel.DigestRepository;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

/** Digests in memory, the zero setup default. */
@SecondaryAdapter
@Repository
@Profile("!postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class InMemoryDigestRepository implements DigestRepository {

    private final Map<String, Digest> digests = new LinkedHashMap<>();

    @Override
    public synchronized Optional<Digest> findById(String id) {
        return Optional.ofNullable(digests.get(id));
    }

    @Override
    public synchronized List<Digest> findByOwner(String organizationId, String ownerId) {
        return digests.values().stream()
                .filter(found -> found.organizationId().equals(organizationId) && found.ownerId().equals(ownerId))
                .sorted(Comparator.comparing(Digest::creationDate)).toList();
    }

    @Override
    public synchronized List<Digest> findDue(Instant now) {
        return digests.values().stream().filter(found -> !found.nextRun().isAfter(now)).toList();
    }

    @Override
    public synchronized Digest save(Digest digest) {
        digests.put(digest.id(), digest);
        return digest;
    }

    @Override
    public synchronized void delete(String id) {
        digests.remove(id);
    }
}
