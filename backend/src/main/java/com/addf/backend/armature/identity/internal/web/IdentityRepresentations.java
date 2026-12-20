package com.addf.backend.armature.identity.internal.web;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.addf.backend.armature.identity.Role;
import com.addf.backend.armature.identity.internal.RoleAssignmentRecord;
import com.addf.backend.armature.identity.internal.UserAccount;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * How users, roles, and role assignments look on the wire (TMF 630: {@code id}, {@code href},
 * {@code @type} on each). Hrefs are relative to the deployment, with no version in the path
 * (ADR-0020). A user never shows its password hash or whether it is enabled.
 */
public final class IdentityRepresentations {

    public static final Set<String> USER_ATTRIBUTES = Set.of("id", "href", "@type", "name", "email", "organization");
    public static final Set<String> ROLE_ATTRIBUTES = Set.of("id", "href", "@type", "name", "scope", "permissions");
    public static final Set<String> ASSIGNMENT_ATTRIBUTES = Set.of("id", "href", "@type", "user", "role", "scope",
            "created");

    /** A reference to another resource: TMF 630's {@code id} and {@code href}, with its name where it has one. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Ref(String id, String href, @JsonProperty("@type") String type, String name) {
    }

    /** What an assignment applies to, named by TMF 630's {@code @referredType}. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ScopeRef(String id, String href, @JsonProperty("@referredType") String referredType) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record UserResource(String id, String href, @JsonProperty("@type") String type, String name, String email,
            Ref organization) {
    }

    public record RoleResource(String id, String href, @JsonProperty("@type") String type, String name, String scope,
            List<String> permissions) {
    }

    public record RoleAssignmentResource(String id, String href, @JsonProperty("@type") String type, Ref user,
            Ref role, ScopeRef scope, Instant created) {
    }

    /** {@code POST /roleAssignment}: who gets which role on what. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RoleAssignmentCreate(Ref user, Ref role, ScopeRef scope) {
    }

    private IdentityRepresentations() {
    }

    public static UserResource user(UserAccount user) {
        return new UserResource(user.id(), userHref(user.id()), "User", user.displayName(), user.email(),
                new Ref(user.organizationId(), null, "Organization", null));
    }

    public static RoleResource role(Role role) {
        return new RoleResource(role.id(), roleHref(role.id()), "Role", role.displayName(),
                role.scope().name().toLowerCase(Locale.ROOT),
                role.permissions().stream().map(permission -> permission.code()).sorted().toList());
    }

    /**
     * @param holder the person the assignment names
     * @param scopeHref the {@code href} of the board it applies to
     */
    public static RoleAssignmentResource assignment(RoleAssignmentRecord stored, UserAccount holder,
            String scopeType, String scopeHref) {
        Role role = stored.assignment().role();
        return new RoleAssignmentResource(stored.id(), assignmentHref(stored.id()), "RoleAssignment",
                new Ref(holder.id(), userHref(holder.id()), "User", holder.displayName()),
                new Ref(role.id(), roleHref(role.id()), "Role", role.displayName()),
                new ScopeRef(stored.assignment().scopeId(), scopeHref, scopeType), stored.created());
    }

    public static String userHref(String id) {
        return "/user/" + id;
    }

    public static String roleHref(String id) {
        return "/role/" + id;
    }

    public static String assignmentHref(String id) {
        return "/roleAssignment/" + id;
    }
}
