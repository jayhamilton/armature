package com.addf.backend.armature.identity.internal;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;

/**
 * Users and organizations in memory: the zero setup default (any profile but {@code postgres}),
 * gone when the process stops. It starts with the Default organization, as migration V2 does.
 */
@SecondaryAdapter
@Repository
@Profile("!postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class InMemoryIdentityStore implements IdentityStore {

    private final Map<String, Organization> organizations = new LinkedHashMap<>();
    private final Map<String, UserAccount> users = new LinkedHashMap<>();

    public InMemoryIdentityStore() {
        organizations.put(Organization.DEFAULT.id(), Organization.DEFAULT);
    }

    @Override
    public synchronized Optional<UserAccount> userById(String id) {
        return Optional.ofNullable(users.get(id));
    }

    @Override
    public synchronized Optional<UserAccount> userByEmail(String email) {
        return users.values().stream().filter(user -> user.email().equalsIgnoreCase(email)).findFirst();
    }

    @Override
    public synchronized List<UserAccount> usersInOrganization(String organizationId) {
        return users.values().stream().filter(user -> user.organizationId().equals(organizationId))
                .sorted(Comparator.comparing(UserAccount::email, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    @Override
    public synchronized Optional<Organization> organization(String id) {
        return Optional.ofNullable(organizations.get(id));
    }

    @Override
    public synchronized void save(Organization organization) {
        organizations.put(organization.id(), organization);
    }

    @Override
    public synchronized void save(UserAccount user) {
        if (!organizations.containsKey(user.organizationId())) {
            throw new IllegalArgumentException("No organization " + user.organizationId());
        }
        userByEmail(user.email()).filter(other -> !other.id().equals(user.id())).ifPresent(other -> {
            throw new IllegalArgumentException("Another user has the email " + user.email());
        });
        users.put(user.id(), user);
    }
}
