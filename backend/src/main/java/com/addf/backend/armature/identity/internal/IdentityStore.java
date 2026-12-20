package com.addf.backend.armature.identity.internal;

import java.util.List;
import java.util.Optional;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;

/**
 * Where users and organizations are kept. Two adapters, like boards: in memory on the default
 * profile and PostgreSQL on the {@code postgres} profile; both pass {@code IdentityStoreContract}.
 */
@SecondaryPort
@DesignPattern(pattern = Pattern.ADAPTER, role = "Target", doc = "docs/patterns/adapter.md")
@SolidPrinciple(value = Principle.LISKOV_SUBSTITUTION, note = "Every adapter passes IdentityStoreContract.")
public interface IdentityStore {

    Optional<UserAccount> userById(String id);

    /** Emails are matched without regard to case. */
    Optional<UserAccount> userByEmail(String email);

    /** The organization's users, by email. */
    List<UserAccount> usersInOrganization(String organizationId);

    Optional<Organization> organization(String id);

    /** Inserts the organization, or renames it if its id exists. */
    void save(Organization organization);

    /**
     * Inserts the user, or replaces the stored one with the same id.
     *
     * @throws IllegalArgumentException when the organization does not exist, or another user has the email
     */
    void save(UserAccount user);
}
