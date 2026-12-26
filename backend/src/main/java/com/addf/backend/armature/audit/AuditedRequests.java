package com.addf.backend.armature.audit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import com.addf.backend.armature.audit.AuditEvent.Outcome;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.CurrentActor;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Records requests as they end (SPEC-INC-10, 10a): every request that asks for a change, with its outcome, and every
 * refusal (401 or 403), whatever was asked. A read that succeeds is not recorded. The action is named from the
 * mapping that answered, so a new resource is audited with no code of its own: {@code POST /board/{id}/lock} is
 * {@code board.lock}, {@code PATCH /board/{id}} is {@code board.update}, {@code DELETE /hub/{id}} is
 * {@code hub.delete}.
 *
 * <p>Some paths ask for changes too often, or through their own protocol, to be worth an entry each: the assistant's
 * chat (what it proposes is applied through {@code /boardComposition}, which is recorded), the MCP transport, the
 * webhooks services send, and the demo services' controls. Their refusals are still recorded.
 */
@Configuration(proxyBeanMethods = false)
class AuditedRequests implements HandlerInterceptor, WebMvcConfigurer {

    private static final Set<String> SAFE = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    /** First path segments whose changes are not recorded one by one (refusals still are). */
    private static final Set<String> UNRECORDED_CHANGES = Set.of("api", "mcp", "sse", "listener", "demo",
            "eventStream", "error");

    /** Actions with names of their own, by mapping. */
    private static final Map<String, String> NAMED = Map.of("/a2a", "a2a.request");

    private final AuditTrail trail;
    private final CurrentActor current;

    AuditedRequests(AuditTrail trail, CurrentActor current) {
        this.trail = trail;
        this.current = current;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this);
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
            Exception failure) {
        int status = response.getStatus();
        boolean refused = status == 401 || status == 403;
        String pattern = String.valueOf(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE));
        if (!refused && (SAFE.contains(request.getMethod()) || UNRECORDED_CHANGES.contains(firstSegment(pattern)))) {
            return;
        }
        Optional<Actor> actor = current.get();
        Outcome outcome = refused ? Outcome.REFUSED : status < 400 ? Outcome.SUCCEEDED : Outcome.FAILED;
        trail.record(actor.map(Actor::organizationId).orElse(null), actor.map(Actor::userId).orElse(null),
                actor.map(Actor::displayName).orElse(null),
                actor.map(Actor::peer).map(peer -> peer.clientId()).orElse(null),
                action(request.getMethod(), pattern, variables(request)), outcome, firstSegment(pattern), resourceId(request, response),
                request.getMethod() + " " + request.getRequestURI() + " answered " + status);
    }

    /**
     * The action a mapping stands for: the literal segments joined with dots, then what the method asks, unless the
     * last literal is itself the operation ({@code POST /board/{id}/lock}).
     */
    static String action(String method, String pattern, Map<String, String> variables) {
        String named = NAMED.get(pattern);
        if (named != null) {
            return named;
        }
        // A variable that can only be one of a few words ({transition:publish|lock}) is the operation itself.
        List<String> segments = Stream.of(pattern.replaceFirst("^/", "").split("/"))
                .map(segment -> segment.startsWith("{") && segment.contains(":") && segment.contains("|")
                        ? variables.getOrDefault(segment.substring(1, segment.indexOf(':')), segment) : segment)
                .toList();
        List<String> literals = new ArrayList<>();
        segments.stream().filter(segment -> !segment.isBlank() && !segment.startsWith("{")).forEach(literals::add);
        if (literals.isEmpty()) {
            return "request." + method.toLowerCase(java.util.Locale.ROOT);
        }
        boolean endsInOperation = literals.size() > 1 && !segments.getLast().startsWith("{")
                && segments.size() > 2 && "POST".equals(method);
        if (endsInOperation) {
            return String.join(".", literals);
        }
        String verb = switch (method) {
            case "POST" -> "create";
            case "PATCH" -> "update";
            case "PUT" -> "replace";
            case "DELETE" -> "delete";
            default -> "read";
        };
        return String.join(".", literals) + "." + verb;
    }

    private static String firstSegment(String pattern) {
        String trimmed = pattern.replaceFirst("^/", "");
        int slash = trimmed.indexOf('/');
        return slash < 0 ? trimmed : trimmed.substring(0, slash);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> variables(HttpServletRequest request) {
        Object variables = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        return variables instanceof Map<?, ?> map ? (Map<String, String>) map : Map.of();
    }

    /** The {@code id} the path named, or the one a creation's {@code Location} names. */
    @SuppressWarnings("unchecked")
    private static String resourceId(HttpServletRequest request, HttpServletResponse response) {
        Object variables = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        if (variables instanceof Map<?, ?> map && map.get("id") != null) {
            return String.valueOf(((Map<String, Object>) map).get("id"));
        }
        String location = response.getHeader("Location");
        if (location != null && location.contains("/")) {
            return location.substring(location.lastIndexOf('/') + 1);
        }
        return null;
    }
}
