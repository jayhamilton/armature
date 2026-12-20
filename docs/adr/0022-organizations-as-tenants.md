# 22. Organizations as tenants; another tenant's board is not found

## Status

Accepted (decided by the owner on 2026-12-19 with SPEC-INC-01c, decisions 2, 5, and 6; first
implemented in INC-01c). Refined by ADR-0024: since INC-01c2 `AccessPolicy` applies the tenant
rule, and inside an organization roles decide.

## Context and Problem Statement

Boards are about to be reached by people who must not see each other's work: customers of
different companies, and later peer agents acting for them. Every board needs an owner and a
boundary, and the API needs a rule for what a person outside the boundary is told.

## Decision Drivers

- The plan names organizations as tenants and sharing as board scoped role assignments (INC-01c2).
- Ids appear in links and logs; they should not reveal which boards exist elsewhere.
- Boards that existed before identity must not be lost, and must not become readable by everyone.
- The zero setup demo (the in memory profile) keeps working, with sign in.

## Considered Options

- Every board belongs to exactly one organization; another organization's board answers `404`.
- The same, but answering `403 not-permitted`.
- No tenant boundary in the data, only role checks.

## Decision Outcome

Chosen option: one organization per board, and `404 resource-not-found` across organizations,
because the answer is then the same as for a board that never existed, so ids give nothing away.

- A board carries an `Ownership`: its organization and the person who created it. Neither can be
  patched.
- Every `BoardService` call takes the `Actor`, and only finds boards in the actor's organization.
  `BoardRepository.findAllInOrganization` lists one tenant's boards.
- Each person belongs to one organization for now; several organizations per person waits until
  a demo needs it.
- Migration V2 creates a `Default` organization and gives it every board that already existed,
  with no owner.
- Identity runs on both profiles: an in memory `IdentityStore` (with the `Default` organization)
  and a PostgreSQL one, both passing `IdentityStoreContract`.
- `403 not-permitted` is kept for INC-01c2, for a person inside the organization who knows the
  board exists but lacks a permission.

### Consequences

- Good: cross tenant reads, changes, and deletes are refused in the domain, not in each controller.
- Good: the in memory demo shows sign in and tenancy with no database.
- Bad: inside an organization every member sees every board until INC-01c2 narrows it to owners,
  people it is shared with, and admins.
- Bad: a support person who serves many organizations needs the Platform Admin role or a later
  multi organization membership.

## More Information

`docs/architecture/sequences/sign-in-bff.puml`, `TenantIsolationApiTest`,
`backend/src/main/resources/db/migration/V2__identity.sql`, ADR-0011.
