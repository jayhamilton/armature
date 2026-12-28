package com.addf.backend.armature.identity.internal;

import static com.addf.backend.armature.identity.internal.web.SignInPageController.DEVICE_CONSENT;
import static com.addf.backend.armature.identity.internal.web.SignInPageController.DEVICE_DONE;
import static org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher.pathPattern;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.Set;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.PermissionEvaluator;
import org.springframework.security.access.expression.method.DefaultMethodSecurityExpressionHandler;
import org.springframework.security.access.expression.method.MethodSecurityExpressionHandler;
import org.springframework.security.config.Customizer;
import org.springframework.security.authorization.AuthorizationEventPublisher;
import org.springframework.security.authorization.SpringAuthorizationEventPublisher;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2TokenExchangeCompositeAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.DelegatingAuthenticationEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.firewall.RequestRejectedHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;

/**
 * Two security filter chains in one process (ADR-0011).
 *
 * <ol>
 * <li><b>The issuer</b>: Spring Security's OAuth2 authorization server (discovery, JWKS, authorization
 * code with PKCE, device authorization, tokens, userinfo) and its sign in form. It keeps its own
 * signed in session under its own key, exactly as if it were another server, so the rest of
 * Armature cannot tell it is local.</li>
 * <li><b>Armature</b>: a plain OIDC client (the backend for frontend sign in, an HttpOnly session
 * cookie) and resource server (bearer tokens checked for issuer and audience). The board resources
 * need either; every other path is open until the hosts can sign in (INC-01d, decision 4).</li>
 * </ol>
 *
 * <p>Switching to an external provider is configuration: point the client and resource server at
 * its issuer and switch this class off. No controller or domain class changes.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
class IdentitySecurityConfiguration {

    /** Every access token Armature issues names this audience; the resource server requires it. */
    static final String AUDIENCE = "armature";

    /**
     * Resources that need a signed in user: boards (INC-01c), sharing (INC-01c3), compositions (INC-03a), and
     * the MCP server's SSE stream and message endpoint (INC-03c), whose tools act as the token's user, a
     * board's event stream (INC-04c), and the A2A JSON-RPC endpoint (INC-08), whose skills act for a person. The
     * agent card at {@code /.well-known/agent-card.json} stays open: it is how a peer learns how to sign in.
     */
    static final List<String> SIGNED_IN_RESOURCES = List.of("/board", "/boardComposition", "/gadgetInstance",
            "/roleAssignment", "/user", "/role", "/sse", "/mcp", "/eventStream", "/a2a",
            // Added by the penetration test (SPEC-INC-10, 10c): these always needed a person, but the controllers
            // asked, so a refusal lacked WWW-Authenticate and a change with the session cookie needed no CSRF token.
            "/answer", "/pinnedAnswer", "/hub", "/notification", "/notificationPreference", "/digest", "/auditEvent",
            "/capability",
            // Open to read until SPEC-INC-14, 14a: it told anyone the addresses of an organization's systems.
            "/api/endpoints", "/approvedHost", "/dataset",
            // A person's own theme (SPEC-INC-17).
            "/appearance");

    /** {@link #SIGNED_IN_RESOURCES} and everything under them. */
    static final String[] SIGNED_IN_PATHS = SIGNED_IN_RESOURCES.stream()
            .flatMap(path -> Stream.of(path, path + "/**")).toArray(String[]::new);

    /** Where the browser starts the backend for frontend sign in (the client registration's id). */
    static final String BFF_SIGN_IN = "/oauth2/authorization/armature";

    @Bean
    @Order(1)
    SecurityFilterChain issuerChain(HttpSecurity http, RegisteredClientRepository clients) throws Exception {
        HttpSessionSecurityContextRepository issuerSession = new HttpSessionSecurityContextRepository();
        issuerSession.setSpringSecurityContextKey("ARMATURE_ISSUER_SECURITY_CONTEXT");
        HttpSessionRequestCache issuerRequests = new HttpSessionRequestCache();
        issuerRequests.setSessionAttrName("ARMATURE_ISSUER_SAVED_REQUEST");
        http.oauth2AuthorizationServer(server -> {
            http.securityMatcher(new OrRequestMatcher(server.getEndpointsMatcher(), pathPattern("/login"),
                    pathPattern(DEVICE_CONSENT), pathPattern(DEVICE_DONE)));
            server.oidc(Customizer.withDefaults())
                    .deviceAuthorizationEndpoint(Customizer.withDefaults())
                    // Armature's own consent page and the page after it (SignInPageController), in place of
                    // Spring Security's, which load a stylesheet from another site and end on /?success.
                    .deviceVerificationEndpoint(verification -> verification
                            .consentPage(DEVICE_CONSENT)
                            .deviceVerificationResponseHandler(new SimpleUrlAuthenticationSuccessHandler(DEVICE_DONE))
                            .errorResponseHandler(new SimpleUrlAuthenticationFailureHandler(DEVICE_DONE + "?error")))
                    .clientAuthentication(authentication -> authentication
                            .authenticationConverter(DeviceClientAuthentication.converter("/oauth2/device_authorization",
                                    "/oauth2/token"))
                            .authenticationProvider(DeviceClientAuthentication.provider(clients)));
        });
        return http
                .authorizeHttpRequests(requests -> requests.requestMatchers("/login").permitAll()
                        .anyRequest().authenticated())
                // Drawn by SignInPageController, to match the web hosts; Spring Security still handles what it posts.
                .formLogin(form -> form.loginPage("/login"))
                .securityContext(context -> context.securityContextRepository(issuerSession))
                .requestCache(cache -> cache.requestCache(issuerRequests))
                .exceptionHandling(errors -> errors.defaultAuthenticationEntryPointFor(
                        new LoginUrlAuthenticationEntryPoint("/login"), htmlRequests()))
                .build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain armatureChain(HttpSecurity http, ProblemAuthenticationEntryPoint problems,
            ProblemAccessDeniedHandler refusals, @Value("${armature.identity.issuer}") String issuer) throws Exception {
        LinkedHashMap<RequestMatcher, AuthenticationEntryPoint> byClient = new LinkedHashMap<>();
        byClient.put(htmlRequests(), new LoginUrlAuthenticationEntryPoint(BFF_SIGN_IN));
        DelegatingAuthenticationEntryPoint signIn = new DelegatingAuthenticationEntryPoint(byClient);
        signIn.setDefaultEntryPoint(problems);
        return http
                .authorizeHttpRequests(requests -> requests.requestMatchers(SIGNED_IN_PATHS).authenticated()
                        .anyRequest().permitAll())
                .oauth2Login(Customizer.withDefaults())
                // RFC 9728 (INC-03c): /.well-known/oauth-protected-resource tells an MCP client, or any other,
                // which issuer to get a token from; every 401 points at it (ProblemAuthenticationEntryPoint).
                .oauth2ResourceServer(server -> server.jwt(Customizer.withDefaults()).authenticationEntryPoint(problems)
                        .protectedResourceMetadata(metadata -> metadata.protectedResourceMetadataCustomizer(resource ->
                                resource.authorizationServer(issuer).scope("openid").scope("profile")
                                        .resourceName("Armature"))))
                .exceptionHandling(errors -> errors.authenticationEntryPoint(signIn).accessDeniedHandler(refusals))
                // A session cookie needs CSRF protection; a bearer token does not, and open paths have nothing to protect.
                .csrf(csrf -> csrf.spa().requireCsrfProtectionMatcher(IdentitySecurityConfiguration::changesWithSession))
                .addFilterAfter(IdentitySecurityConfiguration::renderCsrfCookie, CsrfFilter.class)
                // Row level security (SPEC-INC-10, 10b): a request with nobody signed in sees no organization's rows.
                .addFilterBefore(TenantOfThisThread::markRequest, CsrfFilter.class)
                .logout(Customizer.withDefaults())
                // Security headers (SPEC-INC-10, 10c): no referrer leaves Armature, and a JSON answer can run and
                // frame nothing. HTML pages (the API docs, the sign in page) keep their own needs.
                .headers(headers -> headers.referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER))
                        .addHeaderWriter(IdentitySecurityConfiguration::lockDownJson))
                .build();
    }

    /** The answer's content security policy, when it is JSON: nothing may load or frame it. */
    static void lockDownJson(HttpServletRequest request, HttpServletResponse response) {
        String type = response.getContentType();
        if (type != null && type.contains("json") && !response.containsHeader("Content-Security-Policy")) {
            response.setHeader("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'; sandbox");
        }
    }

    /**
     * A request that could ride on the session cookie: it changes something on a signed in path (or
     * signs out), carries no bearer token, and comes with a session.
     */
    static boolean changesWithSession(HttpServletRequest request) {
        boolean safe = List.of("GET", "HEAD", "OPTIONS", "TRACE").contains(request.getMethod());
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        boolean bearer = authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7);
        String path = request.getRequestURI().substring(request.getContextPath().length());
        // The assistant acts as whoever is signed in (INC-03b), so a chat on a session needs the token too.
        boolean protectedPath = path.equals("/logout") || path.startsWith("/api/agent/")
                || SIGNED_IN_RESOURCES.stream()
                        .anyMatch(resource -> path.equals(resource) || path.startsWith(resource + "/"));
        return !safe && !bearer && protectedPath && request.getSession(false) != null;
    }

    /**
     * Spring Security writes the {@code XSRF-TOKEN} cookie only when something reads the token, and with
     * a single page application nothing on the server does. So every request that comes with a session
     * reads it, and a host has the cookie before its first change (INC-01d3).
     */
    static void renderCsrfCookie(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (request instanceof HttpServletRequest http && http.getSession(false) != null
                && request.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken token) {
            token.getToken();
        }
        chain.doFilter(request, response);
    }

    private static RequestMatcher htmlRequests() {
        MediaTypeRequestMatcher html = new MediaTypeRequestMatcher(MediaType.TEXT_HTML);
        html.setIgnoredMediaTypes(Set.of(MediaType.ALL));
        return html;
    }

    /**
     * Spring Security's firewall refuses some addresses outright (an encoded slash, for example)
     * before any controller runs. Answer those with a problem too, like every other refusal.
     */
    @Bean
    RequestRejectedHandler problemForRejectedRequests(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolvers) {
        return (request, response, rejected) -> resolvers.resolveException(request, response, null,
                new ProblemException(ProblemType.INVALID_REQUEST, "The request's address contains characters "
                        + "Armature does not accept, such as an encoded slash or a path traversal."));
    }

    /**
     * {@code hasPermission(...)} in {@code @PreAuthorize} asks {@link AccessPolicyPermissionEvaluator}.
     * Static, and the evaluator lazy, so method security's infrastructure starts before the stores it
     * ends up calling.
     */
    @Bean
    static MethodSecurityExpressionHandler methodSecurityExpressionHandler(@Lazy PermissionEvaluator evaluator) {
        DefaultMethodSecurityExpressionHandler handler = new DefaultMethodSecurityExpressionHandler();
        handler.setPermissionEvaluator(evaluator);
        return handler;
    }

    /**
     * Publishes a refusal by the request rules (someone with no session or token on a signed in path) as an
     * application event, so the audit trail can record it (SPEC-INC-10, 10a). Method security publishes its
     * refusals the same way; the audit trail records those from the answer instead.
     */
    @Bean
    AuthorizationEventPublisher authorizationEventPublisher(ApplicationEventPublisher events) {
        return new SpringAuthorizationEventPublisher(events);
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /** Bearer tokens: signed by this issuer's key, from this issuer, for Armature, and not expired. */
    @Bean
    JwtDecoder jwtDecoder(JWKSource<SecurityContext> keys, @Value("${armature.identity.issuer}") String issuer) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSource(keys).build();
        JwtClaimValidator<List<String>> audience = new JwtClaimValidator<>("aud",
                aud -> aud != null && aud.contains(AUDIENCE));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer),
                audience));
        return decoder;
    }

    /**
     * Adds Armature's audience and the user's organization to every access token. A token a peer agent got by
     * exchanging a person's token with its own as the actor token (RFC 8693 delegation, SPEC-INC-08) also names the
     * peer, in {@code act.sub}: the person stays the subject, and the resource server sees who acts for them.
     */
    @Bean
    OAuth2TokenCustomizer<JwtEncodingContext> armatureClaims(IdentityStore store) {
        return context -> {
            if (!OAuth2TokenType.ACCESS_TOKEN.equals(context.getTokenType())) {
                return;
            }
            context.getClaims().audience(List.of(context.getRegisteredClient().getClientId(), AUDIENCE));
            store.userById(context.getPrincipal().getName())
                    .ifPresent(user -> context.getClaims().claim("org", user.organizationId()));
            if (context.getPrincipal() instanceof OAuth2TokenExchangeCompositeAuthenticationToken delegated
                    && !delegated.getActors().isEmpty()) {
                context.getClaims().claim("act", Map.of("sub", delegated.getActors().getFirst().getSubject()));
            }
        };
    }
}
