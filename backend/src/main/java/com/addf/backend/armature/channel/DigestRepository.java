package com.addf.backend.armature.channel;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/**
 * Where digests are kept: in memory by default, PostgreSQL on the {@code postgres} profile.
 *
 * <h2>Pattern</h2>
 * Adapter, from the domain's side: this is the port.
 *
 * <h2>Principle</h2>
 * Liskov substitution: both adapters pass {@code DigestRepositoryContract}.
 *
 * <h2>Why here</h2>
 * A weekly digest has to outlive more than a week of restarts.
 *
 * <h2>How to extend</h2>
 * Implement this interface as a {@code @SecondaryAdapter} and extend the contract test.
 *
 * <h2>See also</h2>
 * {@code docs/patterns/adapter.md}.
 */
@SecondaryPort
@DesignPattern(pattern = Pattern.ADAPTER, role = "Target", doc = "docs/patterns/adapter.md")
@SolidPrinciple(value = Principle.LISKOV_SUBSTITUTION, note = "Every adapter passes DigestRepositoryContract.")
public interface DigestRepository {

    Optional<Digest> findById(String id);

    /** One person's digests, oldest first. */
    List<Digest> findByOwner(String organizationId, String ownerId);

    /** Every digest due at {@code now} (its next run is not after it). */
    List<Digest> findDue(Instant now);

    /** Inserts a new digest, or replaces the one with its id. */
    Digest save(Digest digest);

    void delete(String id);
}
