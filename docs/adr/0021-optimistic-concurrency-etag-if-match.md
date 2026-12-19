# 21. Optimistic concurrency with the board version as ETag and If-Match

## Status

Accepted (decided by the owner on 2026-12-19 with SPEC-INC-01b; first implemented in INC-01b)

## Context and Problem Statement

Boards are about to be edited from more than one place: two browsers, a phone, the assistant, and
later peer agents and the local first sync in INC-01d. Without a guard, the last write wins and an
earlier change is silently lost. How does the API stop a change made from an old copy from
overwriting a newer one?

## Decision Drivers

- Local first sync (ADR-0010) needs a version it can send back and a clear refusal it can act on.
- Every error is an RFC 9457 problem with a help page and remediation links (ADR-0019).
- A board is one aggregate that loads and saves as a unit (ADR-0003).
- Simple clients (curl, the `.http` walkthrough, scripts) should keep working for creates and deletes.

## Considered Options

- Optimistic concurrency: the board's `version` as a strong `ETag`, `If-Match` required on `PATCH`.
- Pessimistic locking: a client takes a lock before editing.
- Last write wins, with a change history to recover from.

## Decision Outcome

Chosen option: optimistic concurrency, because conflicts are rare, nothing has to be held open,
and HTTP already defines the headers and status codes for it.

- Every board, row, and gadget instance response carries `ETag: "<board version>"`. Rows and
  gadget instances use their board's version, because the board is the unit that saves and
  conflicts.
- `PATCH` requires `If-Match`; without it the answer is `428 precondition-required`. A tag that
  does not match the current version is `412 board-version-conflict`, whose `_links.current` is
  the board to reload. `If-Match: *` means "whatever is there"; weak tags never match.
- `DELETE` and the `POST`s that change a board honor `If-Match` when sent and do not require it.
- Every save is a compare and set on `version` in every `BoardRepository` adapter, so two changes
  racing from the same version cannot both be applied, whatever the client sent.

### Consequences

- Good: no lost updates; a client always knows what to do next (reload, reapply, resend).
- Good: the sync engine in INC-01d gets exactly what it needs from the API.
- Bad: one counter per board means a change to one gadget makes another client's copy of a
  different gadget on the same board stale; the sync engine can merge such non overlapping
  changes and retry.
- Bad: every `PATCH` client must keep the `ETag` it read.

## More Information

`docs/api/tmf630-conformance.md` (rules and tests), `docs/architecture/sequences/board-version-conflict.puml`,
`docs/help/problems/board-version-conflict.md`, `docs/help/problems/precondition-required.md`.
