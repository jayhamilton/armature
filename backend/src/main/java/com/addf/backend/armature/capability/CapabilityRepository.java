package com.addf.backend.armature.capability;

import java.util.List;
import java.util.Optional;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/**
 * Where capabilities are kept: in memory by default, PostgreSQL on the {@code postgres} profile.
 *
 * <h2>Pattern</h2>
 * Adapter, from the domain's side: this is the port.
 *
 * <h2>Principle</h2>
 * Liskov substitution: both adapters pass {@code CapabilityRepositoryContract}.
 *
 * <h2>Why here</h2>
 * Two adapters, as for boards and answers: a registered capability, its state, and its settings outlive a
 * restart in production, and the demo needs none of it.
 *
 * <h2>How to extend</h2>
 * Implement this interface as a {@code @SecondaryAdapter} and extend the contract test.
 *
 * <h2>See also</h2>
 * {@code docs/patterns/adapter.md}.
 */
@SecondaryPort
@DesignPattern(pattern = Pattern.ADAPTER, role = "Target", doc = "docs/patterns/adapter.md")
@SolidPrinciple(value = Principle.LISKOV_SUBSTITUTION, note = "Every adapter passes CapabilityRepositoryContract.")
public interface CapabilityRepository {

    Optional<Capability> findById(String id);

    /** Every capability, by id. */
    List<Capability> findAll();

    /**
     * Saves as a compare and set on {@code version}: version 1 is inserted when the id is free; any other
     * version replaces the stored one only when it is one lower.
     *
     * @throws CapabilityChangedException when the stored capability is not the one this was made from
     */
    Capability save(Capability capability);

    /** Forgets a capability. */
    void delete(String id);
}
