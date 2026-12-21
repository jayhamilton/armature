package com.addf.backend.armature.identity.internal;

import java.util.List;
import java.util.Optional;

import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.problem.AuthenticationRequiredException;

/**
 * Lets a controller method declare an {@link Actor} parameter. {@link Principals} and
 * {@link ActorResolver} turn the session or token into the actor, so controllers never touch Spring
 * Security's types.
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

    /** {@code Actor}, or {@code Optional<Actor>} for an endpoint open to everyone that acts as whoever is signed in. */
    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType().equals(Actor.class) || optionalActor(parameter);
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer container, NativeWebRequest request,
            WebDataBinderFactory binders) {
        Optional<Actor> actor = Principals.actor(SecurityContextHolder.getContext().getAuthentication(), actors);
        if (optionalActor(parameter)) {
            return actor;
        }
        return actor.orElseThrow(() -> new AuthenticationRequiredException(
                        "This request is signed in as someone Armature does not know, or whose account is disabled."));
    }

    private static boolean optionalActor(MethodParameter parameter) {
        return parameter.getParameterType().equals(Optional.class)
                && parameter.nested().getNestedParameterType().equals(Actor.class);
    }
}
