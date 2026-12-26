package com.addf.backend.armature.channel;

import java.util.Optional;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/**
 * Where notification preferences are kept: in memory by default, PostgreSQL on the {@code postgres} profile.
 *
 * <h2>Pattern</h2>
 * Adapter, from the domain's side: this is the port.
 *
 * <h2>Principle</h2>
 * Liskov substitution: both adapters pass {@code NotificationPreferenceRepositoryContract}.
 *
 * <h2>Why here</h2>
 * A person sets their channels once and expects them kept.
 *
 * <h2>How to extend</h2>
 * Implement this interface as a {@code @SecondaryAdapter} and extend the contract test.
 *
 * <h2>See also</h2>
 * {@code docs/patterns/adapter.md}.
 */
@SecondaryPort
@DesignPattern(pattern = Pattern.ADAPTER, role = "Target", doc = "docs/patterns/adapter.md")
@SolidPrinciple(value = Principle.LISKOV_SUBSTITUTION, note = "Every adapter passes NotificationPreferenceRepositoryContract.")
public interface NotificationPreferenceRepository {

    Optional<NotificationPreference> findByOwner(String ownerId);

    /** Inserts or replaces the person's preference. */
    NotificationPreference save(NotificationPreference preference);
}
