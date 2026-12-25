package com.addf.backend.armature.identity.internal;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.addf.backend.armature.identity.DemoUserReady;
import com.addf.backend.armature.identity.Role;
import com.addf.backend.armature.identity.Scope;

/**
 * Creates the demo users at startup (decision 3 of SPEC-INC-01c): Alice (Org Admin), Bob (no role),
 * and Dave (Support Agent) in the Default organization, Carol (Org Admin) in Globex, all with one demo
 * password (SPEC-INC-01c2, decision 5). On by default for the zero setup demo;
 * set {@code armature.identity.demo-users.enabled=false} for anything real. Running it again changes
 * nothing, so a PostgreSQL database keeps the same users across restarts.
 */
@Component
@ConditionalOnBooleanProperty(name = "armature.identity.demo-users.enabled", matchIfMissing = true)
class DemoUsers implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoUsers.class);

    static final Organization GLOBEX = new Organization("globex", "Globex");

    private final IdentityStore store;
    private final RoleAssignmentStore assignments;
    private final PasswordEncoder passwords;
    private final String password;
    private final ApplicationEventPublisher events;

    DemoUsers(IdentityStore store, RoleAssignmentStore assignments, PasswordEncoder passwords,
            @Value("${armature.identity.demo-users.password}") String password, ApplicationEventPublisher events) {
        this.events = events;
        this.store = store;
        this.assignments = assignments;
        this.passwords = passwords;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        store.save(Organization.DEFAULT);
        store.save(GLOBEX);
        add("alice@example.com", "Alice", Organization.DEFAULT, Role.ORG_ADMIN);
        add("bob@example.com", "Bob", Organization.DEFAULT, null);
        add("carol@globex.example", "Carol", GLOBEX, Role.ORG_ADMIN);
        add("dave@example.com", "Dave", Organization.DEFAULT, Role.SUPPORT_AGENT);
        add("erin@example.com", "Erin", Organization.DEFAULT, Role.CAPABILITY_ADMIN);
        log.warn("Demo users are on (alice@example.com, bob@example.com, carol@globex.example, dave@example.com, "
                + "erin@example.com). "
                + "Set armature.identity.demo-users.enabled=false for anything but a demo.");
    }

    /** Creates the user once, and gives them their organization role (SPEC-INC-01c2, decision 5). */
    private void add(String email, String name, Organization organization, Role role) {
        if (store.userByEmail(email).isEmpty()) {
            store.save(new UserAccount(UUID.randomUUID().toString(), organization.id(), email, name,
                    passwords.encode(password), true));
        }
        if (role != null) {
            UserAccount user = store.userByEmail(email).orElseThrow();
            assignments.assign(role.scope() == Scope.PLATFORM ? RoleAssignment.onPlatform(user.id(), role)
                    : new RoleAssignment(user.id(), role, organization.id()));
        }
        events.publishEvent(new DemoUserReady(store.userByEmail(email).orElseThrow().id(), email));
    }
}
