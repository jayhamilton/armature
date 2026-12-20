package com.addf.backend.armature.identity.internal.web;

import java.util.Arrays;
import java.util.List;

import org.springframework.stereotype.Service;

import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Role;
import com.addf.backend.armature.identity.internal.IdentityStore;
import com.addf.backend.armature.identity.internal.UserAccount;
import com.addf.backend.armature.problem.ResourceNotFoundException;

/**
 * Who is in the caller's organization, and which roles exist: what a person needs to know to share
 * a board. Read only. Another organization's people are not found, the same as people who do not
 * exist (ADR-0022).
 */
@Service
public class IdentityDirectory {

    private final IdentityStore users;

    public IdentityDirectory(IdentityStore users) {
        this.users = users;
    }

    public List<UserAccount> members(Actor actor) {
        return users.usersInOrganization(actor.organizationId());
    }

    public UserAccount member(Actor actor, String id) {
        return users.userById(id).filter(user -> user.organizationId().equals(actor.organizationId()))
                .orElseThrow(() -> new ResourceNotFoundException("user", id));
    }

    public List<Role> roles() {
        return Arrays.asList(Role.values());
    }

    public Role role(String id) {
        return Arrays.stream(Role.values()).filter(role -> role.id().equals(id)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("role", id));
    }
}
