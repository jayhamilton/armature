package com.addf.backend.armature.identity;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Another organization's agent, acting for a person (SPEC-INC-08, 08b): the OAuth client Armature's issuer knows it
 * as, and the permissions the person and the issuer allowed it, from the scopes of its token. Whatever the person may
 * do, the peer may do only what is also {@link #granted()}: {@link AccessPolicy} asks both.
 *
 * @param clientId the peer's client id, the token's {@code act.sub}
 * @param granted the permissions its token's scopes name; other scopes grant nothing
 */
@ValueObject
public record PeerAgent(String clientId, Set<Permission> granted) {

    public PeerAgent {
        granted = granted.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(granted));
    }

    /** A peer with the permissions these scopes name, in a token's {@code scope} form: codes such as {@code board:read}. */
    public static PeerAgent fromScopes(String clientId, Iterable<String> scopes) {
        Set<Permission> granted = EnumSet.noneOf(Permission.class);
        for (String scope : scopes) {
            Arrays.stream(Permission.values()).filter(permission -> permission.code().equals(scope))
                    .forEach(granted::add);
        }
        return new PeerAgent(clientId, granted);
    }

    public boolean grants(Permission permission) {
        return granted.contains(permission);
    }
}
