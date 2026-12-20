# 26. Sharing is a board scope assignment, one role per person per board

## Status

Accepted (taken with SPEC-INC-01c3, decisions 1 to 6, under ADR-0025; first implemented in
INC-01c3). Builds on ADR-0024.

## Context and Problem Statement

INC-01c2 made a board visible only to its owner and to organization roles, and its `AccessPolicy`
already reads roles assigned on a board. Nothing wrote such assignments yet. The plan says sharing a
board "is simply an assignment at board scope". How should the API expose it, which module owns it,
and what happens to a board's shares when the board goes?

## Decision Drivers

- `AccessPolicy` stays the one place that decides; sharing must not add a second.
- Module dependencies point one way: board depends on identity, never the reverse (ADR-0024's
  `ScopedResources`).
- A "shared with" list should show one line per person.
- Sharing stays inside one organization, and refusals reveal nothing about other organizations.

## Considered Options

1. Where the resources live: the identity module (adding `tmf` to its dependencies), or a new
   `sharing` module.
2. How identity hears that a board was removed: a board owned `BoardRemoved` event (identity would
   depend on board), an identity owned `ProtectedResourceRemoved` event the board publishes, or a
   direct call.
3. How an assignment is named: a stored id, or one derived from user, role, and board.
4. A second share for the same person and board: refused with `409`, replacing the first, or allowed.
5. Organization scope assignments through the API now, or later with administration.
6. Who sees a board's shares: its readers, or only those who may share it.

## Decision Outcome

- **Identity owns `/roleAssignment`, `/user`, and `/role`,** in `identity.internal.web`, and may
  now use `tmf`, which depends only on `patterns` and `problem`, so no cycle appears.
- **Identity owns the event.** `BoardService.delete` publishes `ProtectedResourceRemoved(BOARD,
  id)`; identity removes every assignment on that board. A plain synchronous application event until
  INC-02 moves domain events into the JDBC publication registry.
- **Assignments have a stored id and a `created` time** (migration V4); the four columns that say
  what is assigned stay unique.
- **A person holds one role on a board.** A second share is the new `409 already-shared` problem,
  linking the existing assignment as `current`. Assignments never change; to change a role, remove
  and share again.
- **Board scope only, for now.** Organization and platform roles are assigned by `DemoUsers` today
  and through administration later.
- **Readers see who a board is shared with;** removing a share needs `board:share`, except that a
  person may always remove their own.

### Consequences

- Good: no change to `AccessPolicy` or to the permissions matrix; the policy's board scope rule
  simply starts finding assignments.
- Good: refusals stay consistent: an unreadable board is `404`, a readable one that may not be
  shared is `403 not-permitted` naming `board:share`, from the same evaluator as the board resources.
- Bad: changing someone's role takes two requests until a PATCH is added.
- Bad: until INC-02, a failure in the listener after a board is deleted leaves assignments that
  point at no board. They grant nothing, but they stay in the table.

## More Information

`backend/src/main/java/com/addf/backend/armature/identity/internal/web/SharingService.java`,
`docs/security/README.md`, `docs/architecture/sequences/share-a-board.puml`,
`backend/http/sharing.http`, ADR-0022, ADR-0024, ADR-0025.
