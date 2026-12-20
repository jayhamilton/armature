# 27. Local first sync: client chosen ids, an outbox of changes, pull until events

## Status

Accepted (taken with SPEC-INC-01d, decisions 2 to 6, under ADR-0025; first implemented in INC-01d1).
Refines the plan's principle 6 ("Local first, with background sync to the backend").

## Context and Problem Statement

The plan says the UI works on a local copy, records each edit in an outbox, sends it with `PATCH`,
`If-Match`, and `ETag`, and turns a stale change into the `board-version-conflict` problem. Three
things it leaves open decide whether that works: what the client calls a board it made offline before
the server has seen it, what exactly the outbox holds when rows and gadget instances are separate
resources, and how changes made elsewhere reach a client before there is an event feed.

## Decision Drivers

- A local copy must never need renaming, and a request sent twice (because its answer was lost) must
  do no harm.
- A change has to be applied locally now, sent later, and applied again on a newer copy after a
  conflict.
- The engine is framework free (`@armature/core`), so Angular, React, and later hosts behave the same.
- No dependency outside the plan's policy.

## Considered Options

1. Ids: chosen by the client (UUIDs), or temporary ids the client renames when the server answers.
2. The outbox: JSON Patch operations only, or the requests themselves, described as a change kind and
   its arguments.
3. Changes made elsewhere: pulled on start, focus, reconnect, and after a conflict, or wait for the
   SSE event feed before the hosts sync at all.

## Decision Outcome

- **Clients choose ids.** `POST /board` (and its rows), `POST /board/{id}/row`, and
  `POST /gadgetInstance` accept an optional UUID `id`. A create repeated with an id it already made,
  on a board the caller may read, answers `200` with the resource as it is, checked before
  `If-Match`, because the retry carries the version from before its first attempt.
- **The outbox holds change kinds.** Each pending change is a kind (`describeBoard`, `placeGadget`,
  ...) and its arguments; `CHANGE_KINDS` maps each kind to how it changes the local copy and to the
  request that makes it. Board details travel as JSON Patch, rows and gadget instances as their own
  resources' requests. Deleting a row or gadget instance now answers with the board's new `ETag`, so
  the next change can be sent.
- **Pull until there are events.** `BoardSync.pull()` replaces every local copy with nothing pending.
  INC-02's domain events bring the SSE feed the plan describes; the pull stays as the catch up after
  being offline.
- **Conflicts:** the board stops, the rest go on, and the person chooses *reload* or *reapply*; *keep
  mine as a copy* arrives with the React host.
- **The store is a port** (`BoardStore`) with an in memory adapter now and IndexedDB in INC-01d2, tested
  there in a real browser, because node has no IndexedDB and `fake-indexeddb` is not in the policy.

### Consequences

- Good: a board made offline is the same board, with the same id, on every device and in every queued
  request.
- Good: a lost answer is harmless to retry, so the engine can resend after any network failure.
- Good: a new kind of change is one new entry in `CHANGE_KINDS`.
- Bad: until INC-02, another device's change shows only at the next pull, not live.
- Bad: ids are visible before the server accepts them; a UUID collision would be refused as
  `invalid-request`, not merged.

## More Information

`web/packages/core/src/boards/`, `backend/src/main/java/com/addf/backend/armature/board/ClientIds.java`,
`docs/architecture/sequences/board-sync.puml`, `docs/api/tmf630-conformance.md`, ADR-0021.
