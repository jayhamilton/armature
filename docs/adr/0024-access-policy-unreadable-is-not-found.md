# 24. AccessPolicy decides; an unreadable board is not found, and owners hold Owner by ownership

## Status

Accepted (decided by the owner on 2026-12-20 with SPEC-INC-01c2, decisions 2, 3, and 4; first
implemented in INC-01c2). Refines ADR-0022.

## Context and Problem Statement

INC-01c gave every board an organization and an owner, and kept other organizations out. Inside an
organization every member still saw and changed every board. The plan's roles (Viewer, Editor,
Owner on a board; Org Admin and Support Agent in an organization; Capability Admin and Platform
Admin on the platform) now decide instead, through one `AccessPolicy`. Three questions needed an
answer: where a board's Owner role comes from, what a member is told about a board they may not
read, and which roles travel with the caller.

## Decision Drivers

- One place decides, so HAL links (INC-02), method security, and agents' tools (INC-03, INC-07)
  cannot disagree.
- Ids appear in links and logs; they should not reveal which boards exist (ADR-0022).
- A person may be shared thousands of boards; a check only ever needs one board's roles.
- Avoid writes that span two modules when one fact already says it.

## Considered Options

1. Owner role: from the board's own `owner`, or an Owner row in `role_assignment` written on create.
2. A board in your own organization that you may not read: `404 resource-not-found`, or `403 not-permitted`.
3. Roles on the `Actor`: organization and platform roles only, or every assignment.

## Decision Outcome

- **Owner by ownership.** The board's `owner`, set once at creation, holds the Owner role's
  permissions on it. Nothing is written to `role_assignment` on create, so there is one source of
  truth and no clean up for owner rows. A second Owner can still be granted by assignment once
  sharing exists (INC-01c3). Boards made before identity have no owner and are reached through
  organization roles.
- **Unreadable is not found.** Without `board:read` a board answers `404`, exactly as one that
  does not exist or belongs to another organization. With `board:read` but without the permission
  an operation needs, it answers `403 not-permitted`, naming the permission. Lists and counts hold
  only what the actor may read.
- **Organization and platform roles on the `Actor`.** `ActorResolver` puts them there on every
  resolve; `AccessPolicy` looks up board roles for the one board it is asked about.
- Enforcement is Spring method security, as the plan says: `@PreAuthorize("hasPermission(#id,
  'Board', 'board:edit')")` on `BoardService`, evaluated by a `PermissionEvaluator` that asks
  `AccessPolicy`. The evaluator finds the resource through the `ScopedResources` the owning module
  registers for its `@type`, so identity never depends on the board module.
- Deleting a board needs `board:archive`, the strongest board permission, until INC-02's lifecycle
  separates archiving from removing.

### Consequences

- Good: refusals say exactly what was missing, and never reveal what the caller cannot see.
- Good: the policy is a small tree of named rules (`docs/patterns/interpreter-specification.md`),
  and `AuthorizationMatrixTest` generates `docs/security/permissions.md` from it.
- Bad: a member who guesses a board id cannot tell "missing" from "not shared with me"; the
  owner or an admin has to share it.
- Bad: tenant isolation now rests on method security being switched on; `TenantIsolationApiTest`
  and `BoardAuthorizationApiTest` fail if it is not.

## More Information

`backend/src/main/java/com/addf/backend/armature/identity/AccessPolicy.java`,
`docs/security/README.md`, `docs/security/permissions.md`, ADR-0011, ADR-0022.
