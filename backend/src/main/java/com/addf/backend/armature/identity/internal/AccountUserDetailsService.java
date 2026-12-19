package com.addf.backend.armature.identity.internal;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

/**
 * The issuer's sign in form: a person types their email, and the authenticated name is their user
 * id, so every token the issuer writes has the stable id as its {@code sub}.
 */
@Component
class AccountUserDetailsService implements UserDetailsService {

    private final IdentityStore store;

    AccountUserDetailsService(IdentityStore store) {
        this.store = store;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        UserAccount user = store.userByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("No user with that email"));
        return User.withUsername(user.id()).password(user.passwordHash()).disabled(!user.enabled()).build();
    }
}
