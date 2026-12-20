package com.addf.backend.armature.identity.internal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.addf.backend.armature.problem.NotPermittedException;

/**
 * Answers a refusal made by Spring Security's filters, before any controller runs, with the
 * {@code not-permitted} problem. In practice that is a change sent from a signed in browser session
 * without its CSRF token; refusals by {@code AccessPolicy} are raised as problems directly.
 */
@Component
class ProblemAccessDeniedHandler implements AccessDeniedHandler {

    private final HandlerExceptionResolver resolvers;

    ProblemAccessDeniedHandler(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolvers) {
        this.resolvers = resolvers;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException denied) {
        String detail = denied instanceof CsrfException
                ? "A change from a signed in browser session needs the CSRF token: send the XSRF-TOKEN cookie's "
                        + "value in the X-XSRF-TOKEN header. Clients that send a bearer token do not need it."
                : "You may not do this.";
        resolvers.resolveException(request, response, null, new NotPermittedException(detail));
    }
}
