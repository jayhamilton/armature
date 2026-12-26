package com.addf.backend.armature.audit;

import com.addf.backend.armature.audit.AuditEvent.Outcome;
import com.addf.backend.armature.identity.CurrentActor;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.InteractiveAuthenticationSuccessEvent;
import org.springframework.security.authorization.event.AuthorizationDeniedEvent;
import org.springframework.stereotype.Component;

/**
 * Records what Spring Security decides before any controller runs (SPEC-INC-10, 10a): a person signing in with their
 * password, a sign in that failed (with the name tried, never the password), a token or client refused, and a
 * request refused by the request rules because nobody was signed in. Refusals inside a request (a permission a method
 * needs) are recorded from the answer by {@link AuditedRequests}.
 */
@Component
class SecurityEventAuditor {

    private final AuditTrail trail;
    private final CurrentActor current;

    SecurityEventAuditor(AuditTrail trail, CurrentActor current) {
        this.trail = trail;
        this.current = current;
    }

    @EventListener
    void signedIn(InteractiveAuthenticationSuccessEvent event) {
        if (!(event.getAuthentication() instanceof UsernamePasswordAuthenticationToken)) {
            return;
        }
        String name = event.getAuthentication().getName();
        trail.record(current.organizationOfUser(name).orElse(null), null, name, null, "identity.signed-in",
                Outcome.SUCCEEDED, null, null, "Signed in with a password");
    }

    @EventListener
    void signInFailed(AbstractAuthenticationFailureEvent event) {
        String kind = event.getAuthentication().getClass().getSimpleName();
        String name = event.getAuthentication().getName();
        if (event.getAuthentication() instanceof UsernamePasswordAuthenticationToken) {
            trail.record(current.organizationOfUser(name).orElse(null), null, name, null, "identity.sign-in-failed",
                    Outcome.REFUSED, null, null, "Sign in failed: " + event.getException().getClass().getSimpleName());
        } else if (kind.startsWith("BearerToken")) {
            // The token itself is never recorded.
            trail.record(null, null, null, null, "identity.token-refused", Outcome.REFUSED, null, null,
                    "A bearer token was refused: " + event.getException().getClass().getSimpleName());
        } else {
            trail.record(null, null, name, null, "identity.client-refused", Outcome.REFUSED, null, null,
                    "A client failed to authenticate (" + kind + ")");
        }
    }

    @EventListener
    void refused(AuthorizationDeniedEvent<?> event) {
        if (!(event.getObject() instanceof HttpServletRequest request)) {
            return;
        }
        String path = request.getRequestURI();
        String first = path.replaceFirst("^/", "").split("/", 2)[0];
        trail.record(null, null, null, null, first + ".request", Outcome.REFUSED, first, null,
                request.getMethod() + " " + path + " refused: nobody signed in");
    }
}
