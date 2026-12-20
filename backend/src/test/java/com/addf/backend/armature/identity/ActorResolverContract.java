package com.addf.backend.armature.identity;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * What every {@link ActorResolver} adapter must do, whichever provider issued the principal. An
 * adapter's test supplies the resolver and the claims its provider would send for a known, enabled
 * user and for a disabled one; the Entra adapter planned for later must pass this suite too.
 */
public abstract class ActorResolverContract {

    protected abstract ActorResolver resolver();

    /** Claims for an enabled user whose actor is {@link #expectedActor()}, which holds at least one role. */
    protected abstract Map<String, Object> knownUserClaims();

    protected abstract Actor expectedActor();

    /** Claims for a user who exists but may not sign in. */
    protected abstract Map<String, Object> disabledUserClaims();

    @Test
    void aKnownUserResolvesToTheirActorAndOrganization() {
        Map<String, Object> claims = knownUserClaims();
        assertThat(resolver().resolve(claims.get("sub").toString(), claims)).hasValue(expectedActor());
    }

    @Test
    void aKnownUserCarriesTheirOrganizationAndPlatformRolesButNoBoardRoles() {
        Map<String, Object> claims = knownUserClaims();
        Actor actor = resolver().resolve(claims.get("sub").toString(), claims).orElseThrow();
        assertThat(actor.roles()).as("the expected actor should hold a role, so this test proves something")
                .isNotEmpty()
                .isEqualTo(expectedActor().roles());
        assertThat(actor.roles()).noneMatch(role -> role.scope() == Scope.BOARD);
    }

    @Test
    void anUnknownSubjectResolvesToNobody() {
        assertThat(resolver().resolve("no-such-user", Map.of("sub", "no-such-user"))).isEmpty();
        assertThat(resolver().resolve(null, Map.of())).isEmpty();
    }

    @Test
    void aDisabledUserResolvesToNobody() {
        Map<String, Object> claims = disabledUserClaims();
        assertThat(resolver().resolve(claims.get("sub").toString(), claims)).isEmpty();
    }
}
