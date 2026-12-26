package com.addf.backend.armature.channel.internal;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.addf.backend.armature.channel.NotificationPreference;
import com.addf.backend.armature.channel.NotificationPreferenceRepository;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

/** Notification preferences in memory, the zero setup default. */
@SecondaryAdapter
@Repository
@Profile("!postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class InMemoryNotificationPreferenceRepository implements NotificationPreferenceRepository {

    private final Map<String, NotificationPreference> preferences = new ConcurrentHashMap<>();

    @Override
    public Optional<NotificationPreference> findByOwner(String ownerId) {
        return Optional.ofNullable(preferences.get(ownerId));
    }

    @Override
    public NotificationPreference save(NotificationPreference preference) {
        preferences.put(preference.ownerId(), preference);
        return preference;
    }
}
