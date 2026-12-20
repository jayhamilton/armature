package com.addf.backend.armature.identity;

/**
 * A resource that roles can be assigned on was removed, so its assignments go too. The module that
 * owns the resource publishes it; identity listens.
 *
 * <p>Identity owns this event, not the board module: if identity listened for a board event it
 * would depend on board, which already depends on identity, and the two would form a cycle
 * (SPEC-INC-01c3, decision 2). The same dependency inversion as {@link ScopedResources}.
 *
 * <p>A plain Spring application event, handled in the same thread. INC-02 moves it into the JDBC
 * event publication registry with the other domain events.
 *
 * @param scope where roles were assigned on it, for example {@link Scope#BOARD}
 * @param id the removed resource's id
 */
public record ProtectedResourceRemoved(Scope scope, String id) {
}
