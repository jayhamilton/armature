package com.addf.backend.armature.identity.internal;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates the demo users at startup (decision 3 of SPEC-INC-01c): Alice and Bob in the Default
 * organization, Carol in Globex, all with one demo password. On by default for the zero setup demo;
 * set {@code armature.identity.demo-users.enabled=false} for anything real. Running it again changes
 * nothing, so a PostgreSQL database keeps the same users across restarts.
 */
@Component
@ConditionalOnBooleanProperty(name = "armature.identity.demo-users.enabled", matchIfMissing = true)
class DemoUsers implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoUsers.class);

    static final Organization GLOBEX = new Organization("globex", "Globex");

    private final IdentityStore store;
    private final PasswordEncoder passwords;
    private final String password;

    DemoUsers(IdentityStore store, PasswordEncoder passwords,
            @Value("${armature.identity.demo-users.password}") String password) {
        this.store = store;
        this.passwords = passwords;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        store.save(Organization.DEFAULT);
        store.save(GLOBEX);
        add("alice@example.com", "Alice", Organization.DEFAULT);
        add("bob@example.com", "Bob", Organization.DEFAULT);
        add("carol@globex.example", "Carol", GLOBEX);
        log.warn("Demo users are on (alice@example.com, bob@example.com, carol@globex.example). "
                + "Set armature.identity.demo-users.enabled=false for anything but a demo.");
    }

    private void add(String email, String name, Organization organization) {
        if (store.userByEmail(email).isEmpty()) {
            store.save(new UserAccount(UUID.randomUUID().toString(), organization.id(), email, name,
                    passwords.encode(password), true));
        }
    }
}
