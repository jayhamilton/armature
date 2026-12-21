package com.addf.backend.armature.identity.internal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.addf.backend.armature.problem.AuthenticationRequiredException;

/**
 * Answers a request that is not signed in with the {@code authentication-required} problem. Spring
 * Security refuses the request before Spring MVC sees it, so this hands the problem to Spring MVC's
 * exception resolvers: {@code ProblemAdvice} writes it exactly like every other problem.
 */
@Component
class ProblemAuthenticationEntryPoint implements AuthenticationEntryPoint {

    /** Where Spring Security serves this resource server's metadata (RFC 9728). */
    static final String PROTECTED_RESOURCE_METADATA = "/.well-known/oauth-protected-resource";

    private final HandlerExceptionResolver resolvers;

    ProblemAuthenticationEntryPoint(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolvers) {
        this.resolvers = resolvers;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException failure) {
        boolean badToken = failure instanceof OAuth2AuthenticationException;
        // RFC 6750: tell token clients how to authenticate, and whether the token they sent was the problem.
        // RFC 9728: and where to learn which issuer gives tokens for this resource (INC-03c, MCP authorization).
        String metadata = ServletUriComponentsBuilder.fromContextPath(request).path(PROTECTED_RESOURCE_METADATA)
                .toUriString();
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, (badToken ? "Bearer error=\"invalid_token\", " : "Bearer ")
                + "resource_metadata=\"" + metadata + "\"");
        String detail = badToken
                ? "The bearer token was refused: it has expired, or it was not issued by this Armature for this API. "
                        + "Get a new token and try again."
                : "This resource needs to know who you are. Sign in through the browser, or send a bearer token "
                        + "from this Armature's issuer in the Authorization header.";
        resolvers.resolveException(request, response, null, new AuthenticationRequiredException(detail));
    }
}
