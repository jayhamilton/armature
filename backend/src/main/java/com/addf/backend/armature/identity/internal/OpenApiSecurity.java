package com.addf.backend.armature.identity.internal;

import java.util.List;
import java.util.Set;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Who may call what, in the OpenAPI description: the ways to sign in (a bearer token from Armature's own
 * issuer, or the browser's session), and which operations need one. The answer comes from the same lists the
 * security filter chain uses ({@link IdentitySecurityConfiguration#SIGNED_IN_RESOURCES} and
 * {@link IdentitySecurityConfiguration#OPEN_TO_READ_RESOURCES}), so the description cannot say a path is open
 * when the chain closes it. What a signed in person may then do is the resource's links, not the description.
 */
@Configuration(proxyBeanMethods = false)
class OpenApiSecurity {

    static final String BEARER = "bearer";
    static final String SESSION = "session";
    static final String ISSUER = "armature";

    private static final Set<PathItem.HttpMethod> READS = Set.of(PathItem.HttpMethod.GET, PathItem.HttpMethod.HEAD,
            PathItem.HttpMethod.OPTIONS);

    @Bean
    GlobalOpenApiCustomizer armatureSecurity() {
        return openApi -> {
            if (openApi.getComponents() == null) {
                openApi.setComponents(new Components());
            }
            openApi.getComponents()
                    .addSecuritySchemes(ISSUER, new SecurityScheme().type(SecurityScheme.Type.OPENIDCONNECT)
                            .openIdConnectUrl("/.well-known/openid-configuration")
                            .description("""
                                    Armature's own OpenID Connect issuer (ADR-0011): the authorization code flow with \
                                    PKCE for a web or desktop client, the device flow (RFC 8628) for a command line."""))
                    .addSecuritySchemes(BEARER, new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer")
                            .bearerFormat("JWT")
                            .description("An access token from Armature's issuer. Needs no CSRF token."))
                    .addSecuritySchemes(SESSION, new SecurityScheme().type(SecurityScheme.Type.APIKEY)
                            .in(SecurityScheme.In.COOKIE).name("JSESSIONID")
                            .description("""
                                    The browser's session after it signs in at /oauth2/authorization/armature. A \
                                    change made with the session also sends the XSRF-TOKEN cookie's value in the \
                                    X-XSRF-TOKEN header."""));
            List<SecurityRequirement> signedIn = List.of(
                    new SecurityRequirement().addList(BEARER),
                    new SecurityRequirement().addList(SESSION),
                    new SecurityRequirement().addList(ISSUER));
            if (openApi.getPaths() == null) {
                return;
            }
            openApi.getPaths().forEach((path, item) -> item.readOperationsMap().forEach((method, operation) -> {
                boolean needsPerson = under(path, IdentitySecurityConfiguration.SIGNED_IN_RESOURCES)
                        || !READS.contains(method) && under(path, IdentitySecurityConfiguration.OPEN_TO_READ_RESOURCES);
                operation.setSecurity(needsPerson ? signedIn : List.of());
            }));
        };
    }

    private static boolean under(String path, List<String> resources) {
        return resources.stream().anyMatch(resource -> path.equals(resource) || path.startsWith(resource + "/"));
    }
}
