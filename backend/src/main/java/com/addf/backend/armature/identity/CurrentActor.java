package com.addf.backend.armature.identity;

import java.util.Optional;

/**
 * Who the current request is signed in as, for code that is not a controller method and so cannot declare an
 * {@link Actor} parameter: a request interceptor, a listener that runs in the request's thread (SPEC-INC-10, the
 * audit trail and row level security).
 */
public interface CurrentActor {

    /** The person this thread's request is signed in as, with the agent acting for them; empty when nobody is. */
    Optional<Actor> get();

    /** The organization of the account with this sign in name (an email address), if there is one. */
    Optional<String> organizationOfUser(String userName);
}
