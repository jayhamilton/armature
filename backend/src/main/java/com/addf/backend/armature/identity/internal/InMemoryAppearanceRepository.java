package com.addf.backend.armature.identity.internal;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.addf.backend.armature.identity.Appearance;
import com.addf.backend.armature.identity.AppearanceRepository;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

/** Each person's appearance in memory, the zero setup default. */
@SecondaryAdapter
@Repository
@Profile("!postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class InMemoryAppearanceRepository implements AppearanceRepository {

    private final Map<String, Appearance> appearances = new ConcurrentHashMap<>();

    @Override
    public Optional<Appearance> findByOwner(String ownerId) {
        return Optional.ofNullable(appearances.get(ownerId));
    }

    @Override
    public Appearance save(Appearance appearance) {
        appearances.put(appearance.ownerId(), appearance);
        return appearance;
    }
}
