package com.addf.backend.armature.identity.internal;

import java.util.List;
import java.util.Map;

import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.problem.AuthenticationRequiredException;

/**
 * Lets a controller method declare an {@link Actor} parameter. The session's OIDC user and a bearer
 * token's JWT both carry claims with a {@code sub}; {@link ActorResolver} turns them into the actor,
 * so controllers never touch Spring Security's types.
 */
@Configuration(proxyBeanMethods = false)
class CurrentActorArgumentResolver implements HandlerMethodArgumentResolver, WebMvcConfigurer {

    private final ActorResolver actors;

    CurrentActorArgumentResolver(ActorResolver actors) {
        this.actors = actors;
        // The actor comes from the session or token, not from the request, so the API docs leave it out.
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(Actor.class);
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(this);
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType().equals(Actor.class);
    }

    @Override
    public Actor resolveArgument(MethodParameter parameter, ModelAndViewContainer container, NativeWebRequest request,
            WebDataBinderFactory binders) {
        Map<String, Object> claims = claims(SecurityContextHolder.getContext().getAuthentication());
        Object subject = claims.get("sub");
        return actors.resolve(subject == null ? null : subject.toString(), claims)
                .orElseThrow(() -> new AuthenticationRequiredException(
                        "This request is signed in as someone Armature does not know, or whose account is disabled."));
    }

    private static Map<String, Object> claims(Authentication authentication) {
        if (authentication == null) {
            return Map.of();
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof Jwt jwt) {
            return jwt.getClaims();
        }
        if (principal instanceof OAuth2AuthenticatedPrincipal user) {
            return user.getAttributes();
        }
        return Map.of();
    }
}
