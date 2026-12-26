package com.addf.backend.armature.a2a;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.addf.backend.armature.identity.Actor;
import org.springframework.stereotype.Component;

/**
 * Who started each task. The SDK's request handler serves any task to anyone who knows its id; Armature answers a
 * task only to the caller that started it, and to anyone else as if it did not exist (ADR-0024), so a task id gives
 * nothing away. Kept in memory, as the SDK keeps the tasks themselves.
 */
@Component
class A2aTaskOwners {

    private final Map<String, String> owners = new ConcurrentHashMap<>();

    /** Records {@code actor} as the task's owner, unless it already has one. */
    void started(String taskId, Actor actor) {
        owners.putIfAbsent(taskId, owner(actor));
    }

    /** Whether {@code actor} may read, continue, or cancel the task: a task nobody started is nobody's. */
    boolean owns(String taskId, Actor actor) {
        return owner(actor).equals(owners.get(taskId));
    }

    /** The person, in their organization, and the agent acting for them: another peer acting for the same person is someone else. */
    static String owner(Actor actor) {
        return actor.organizationId() + "/" + actor.userId() + (actor.peer() == null ? "" : " via " + actor.peer().clientId());
    }
}
