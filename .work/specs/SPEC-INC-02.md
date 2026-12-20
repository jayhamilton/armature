# SPEC-INC-02: Board lifecycle and HATEOAS

Status: **decided on 2026-12-20 under [ADR-0025](../../docs/adr/0025-increments-proceed-without-approval.md).**
The decisions below were taken as recommended. Branch for the first part: `inc/02a-board-transitions-and-links`
from `c92f253` (INC-01 complete, PR #22).

The plan's INC-02: "Board lifecycle `DRAFT`, `PUBLISHED`, `LOCKED`, `ARCHIVED` through `LifecycleEngine`;
HAL assembler emitting links gated by both lifecycle state and the AccessPolicy; remediation links on
problems; lifecycle transitions publish domain events as Spring application events, recorded in the
JDBC event publication registry, with Kafka shaped names, subjects, and schemas; UI renders lock,
publish, remove, configure from links; XState *board editing* machine in the UI."

## Goal and vision outcome

**No assumptions:** what a person or agent may do with a board is what the board's links say, decided in
one place on the server from the board's state and the actor's permissions. Removing the `lock` rule on
the server removes the lock toggle in every host with no UI change. Every transition is a fact other
modules can react to.

## Split (Decision 1)

| Inc | Scope | Demo |
| --- | --- | --- |
| **02a** | Backend: transitions as resources (`POST /board/{id}/publish`, `discard`, `lock`, `unlock`, `archive`), each with `If-Match`, its permission, and the lifecycle's rule; a board that is not editable refuses changes with a new problem, `board-read-only`; HAL `_links` on boards and gadget instances, gated by the lifecycle and `AccessPolicy`, with an `arm` CURIE; remediation links on the two lifecycle problems; the link relation catalog; the board lifecycle state diagram and the sequence *lock a board* | `.http` walkthrough: publish, lock (edits refused, links gone), unlock; a Viewer sees no edit links |
| 02b | Domain events: each transition publishes exactly one `BoardPublished`, `BoardDiscarded`, `BoardLocked`, `BoardUnlocked`, `BoardArchived` as a Spring application event, recorded in Modulith's JDBC publication registry on the `postgres` profile; Kafka shaped names, subjects, and JSON Schemas in `contracts/events`; `docs/api/events/` | A test listens and sees exactly one event per transition; the registry holds them |
| 02c | UI from links: core keeps each board's links with its copy, transitions as queued change kinds the server confirms, the XState *board editing* machine; both hosts render lock, publish, remove, and configure from links; the `armature-add-lifecycle` skill | The conformance suite: a board whose server offers no `arm:lock` shows no lock toggle, in both hosts |

## Scope of INC-02a

1. **Transitions.** `POST /board/{id}/{transition}` for the five `BoardEvent`s, lower case. No body.
   `If-Match` is required, as for every change to a board (ADR-0021); the answer is `200` with the
   board and its new `ETag`. The lifecycle refuses an event the state does not accept with
   `409 transition-not-allowed`; `AccessPolicy` refuses an actor without the permission with
   `403 not-permitted`. Permissions: `publish` needs `board:publish`; `lock` and `unlock`
   `board:lock`; `discard` and `archive` `board:archive`.
2. **Read only states.** `BoardState.editable()`: `DRAFT` and `PUBLISHED` are editable, `LOCKED` and
   `ARCHIVED` are not. Changing a board's details, rows, or gadget instances in a state that is not
   editable is `409 board-read-only` (new problem type, help page, producing test). Deleting a board is
   not an edit: it stays governed by `board:archive` alone.
3. **Links.** Every board representation carries `_links`: `self`, `curies`, and the candidate relations
   below, each present only when the lifecycle allows it and `AccessPolicy` permits the actor. A
   gadget instance carries `self`, `curies`, and `arm:configure` and `arm:remove` on the same terms as
   the board's `arm:configure`. Lists carry each item's links.

   | Relation | Present when | Method on `href` |
   | --- | --- | --- |
   | `arm:configure` | state editable, `board:edit` | `PATCH` the board; rows and gadget instances through their own resources |
   | `arm:remove` | `board:archive` | `DELETE` |
   | `arm:publish`, `arm:discard`, `arm:lock`, `arm:unlock`, `arm:archive` | the state accepts the event, and the event's permission | `POST`, no body, `If-Match` |
   | `arm:share` | `board:share` | `POST /roleAssignment` (its `href` is the board's assignments list) |

4. **CURIE.** `curies: [{ "name": "arm", "href": "https://jayhamilton.github.io/armature/relations/{rel}", "templated": true }]`.
   Each relation has a page in `docs/help/relations/`, published by the user guide (INC-01d5) at the
   CURIE's address, and listed in `docs/api/link-relations.md`.
5. **Remediation links on problems.** `board-read-only` and `transition-not-allowed` carry `current`
   (the board), and the board's lifecycle links the actor may follow (a locked board's `arm:unlock`,
   for someone who may unlock it).
6. **Docs.** State diagram of the board lifecycle; sequence *lock a board*; `docs/api/link-relations.md`;
   the TMF 630 conformance page; the security page; the `.http` walkthrough.

## Out of scope of 02a

Events (02b); hosts reading links, queued transitions, the board editing machine (02c); the root
resource's global links (`GET /`, with administration); links on rows (their changes are the board's
`arm:configure`); `arm:subscribe` (with INC-05's pinned answers).

## Files and modules touched (02a)

| Area | Files |
| --- | --- |
| Board | `BoardState` (+`editable`), `BoardEvent` (+permission, path name), `BoardService` (transition, read only check), `BoardController` (transition endpoint), `BoardRepresentations` (`_links`), a new `BoardLinks` assembler, `GadgetInstanceController` |
| Problem | `ProblemType.BOARD_READ_ONLY`, `docs/help/problems/board-read-only.md` |
| Help | `docs/help/relations/*.md`; the user guide's sidebar |
| Tests | `BoardTransitionApiTest`, `BoardLinksApiTest`; producing test for the new problem; walkthrough |
| Docs | `docs/api/link-relations.md`, state and sequence diagrams, ADR-0028 (links are assembled in house) |

## Tests that gate completion (02a)

`cd backend && ./mvnw -q test` (all, PostgreSQL included in CI); `check-svg.sh`; the user guide build
(relations pages); every other workflow green.

## Size

02a: about 1,300 changed lines (production 450, tests 450, docs and help 400).

## Scope of INC-02b

Branch `inc/02b-board-events` from `2d5292a` (INC-02a merged, PR #23).

1. **One event per transition.** `BoardService.transition` publishes exactly one of `BoardPublished`,
   `BoardDiscarded`, `BoardLocked`, `BoardUnlocked`, `BoardArchived` after the board is saved, in the
   same transaction. A refused transition publishes nothing. `BoardEvent` names each event's record, so
   a new transition cannot forget its event.
2. **Kafka shaped.** Every event is a record marked with jMolecules `@DomainEvent`, carrying `id` (a
   UUID listeners dedupe on), `time`, `subject` (the board id, the future partition key),
   `organization`, `actor` (the user id), `from` and `to` (state names), and `boardVersion`. Its stable
   `type` is `dev.armature.board.<past tense>`, at schema version 1.
3. **Durable.** On the `postgres` profile, Spring Modulith's JDBC event publication registry records a
   publication for each transactional listener in the same transaction as the change, and marks it
   complete when the listener succeeds. Flyway creates the registry's table.
4. **Contracts and catalog.** One JSON Schema per event in `contracts/events/`, a catalog page per
   event in `docs/api/events/` with the CloudEvents mapping, and a contract test that each event's JSON
   has exactly its schema's properties.

## Out of scope of 02b

Production listeners (the first are INC-05's stale pinned answers and INC-09's `/hub`); the AsyncAPI
document and its CI check (with INC-09, the first channel outside the process); removing completed
publications; events for anything but transitions (`GadgetInstanceAdded` and others arrive with their
consumers).

## Tests that gate completion (02b)

- A test listens and sees exactly one event of the right type, subject, states, and version per
  transition, and none for a refused one (in memory profile).
- On PostgreSQL, a transition leaves one completed publication for a test listener.
- Each event's JSON matches its schema's properties and required fields.

## Scope of INC-02c (split in two, decision 12)

**02c1, core** (branch `inc/02c1-core-links-and-transitions` from `ae7bb04`, INC-02b merged, PR #24):

1. **Links in the local copy.** `BoardResource` and `GadgetInstanceResource` carry the server's `_links`.
   After a change is accepted, a board the server answers with replaces the local one when nothing else
   for that board is waiting, so its state and links are the server's; otherwise only its `state` and
   `_links` are taken.
2. **What a person may do: `boardActions(board)`.** The set of `configure`, `remove`, `share`,
   `publish`, `discard`, `lock`, `unlock`, `archive` that the board's links offer. A board with no
   `_links` at all has never been seen by a server (a host with no backend, or a board not sent yet):
   it offers `configure` and `remove`, which is what the hosts allow today, and no transition
   (decision 13).
3. **Transitions as a queued change.** The change kind `transitionBoard` sends `POST /board/{id}/{name}`
   with `If-Match`. Applied here, it leaves the board's state alone and keeps only its `self` link, so
   nothing is offered until the server answers with the new state and links (decision 14). `BoardSync`
   and `HostBoardRepository` refuse a transition the board's links do not offer.
4. **The board editing machine** (XState, the plan's *board editing* machine): `editable`, with
   `open` and `guarded` (the hosts' existing "lock while I look" toggle), `readOnly`, and
   `transitioning`, driven by the board's actions. Hosts ask it whether gadgets may be dragged and
   configured.
5. **The fake server** in core's test support offers `_links`, transitions, and a way to withhold a
   relation, for core's tests and the conformance suite.

**02c2, hosts:** both hosts show publish, lock, unlock, archive, and discard from the board's actions,
make the board read only from the editing machine, remove configure and remove controls the links do
not offer, and the conformance scenario "a board whose server offers no `arm:lock` shows no lock
control" passes in both; the `armature-add-lifecycle` skill.

## Decisions taken

1. **Split in three** (backend transitions and links, events, UI), each with its own demo.
2. **Transitions are sub resources with `POST`** (`/board/{id}/lock`), as the plan's own example
   (`"arm:unlock": { "href": "/board/42/unlock" }`). A `PATCH` of `state` would hide which rule applies
   and mix a transition into a field change.
3. **Links are assembled in house, not with Spring HATEOAS's `RepresentationModel`** (ADR-0028). The
   representations are TMF 630 records that `fields` selection filters; wrapping them in Spring
   HATEOAS models would change how every response renders. A small `BoardLinks` assembler writes plain
   HAL `_links`, which is the format ADR-0004 chose; Spring HATEOAS is not added.
4. **`LOCKED` and `ARCHIVED` refuse edits with one problem, `board-read-only` (409),** naming the state
   in its detail, rather than one problem per state.
5. **`arm:share` follows the permission only, not the state.** Sharing already works in every state
   (INC-01c3); gating it on `PUBLISHED`, as the plan's example lists, would take away what people can do
   today. Revisit if publishing gains a meaning beyond "ready".
6. **The responses stay `application/json`**, with `_links` in the body as plain HAL has it. Offering
   `application/hal+json` by content negotiation waits until a client asks for it.
7. **Events say who and what changed, not the whole board.** A listener that needs the board reads it;
   carrying the board would make every schema change an event version.
8. **Both profiles run transitions in a transaction.** The in memory profile gets a transaction manager
   that only drives transaction synchronization, so a listener that runs after commit behaves the same
   with or without a database. The JDBC registry is turned off there, as is the datasource.
9. **Flyway owns the registry's table** (`V5`, Modulith's version 2 schema); Modulith never creates
   tables. Completed publications are kept for now, which is Modulith's default.
10. **The registry records a publication per listener,** so until a module listens, nothing is recorded.
    02b proves the recording with a test listener rather than adding a listener nobody needs.
11. **No JSON Schema validator is added.** The contract test compares each event's JSON with its
    schema's `properties` and `required` lists; a validator comes with the AsyncAPI check (INC-09).
12. **02c is split** into core (02c1) and hosts (02c2) to keep each under the size guideline; 02c1's
    demo is its tests, 02c2's the conformance scenario.
13. **A board without `_links` keeps today's behaviour** (configure and remove, no transitions), so a
    host with no backend works as before and a board made offline can be edited before it is sent.
    Once a server has answered, only its links count.
14. **A queued transition offers nothing until the server answers,** rather than guessing the next
    state. The client never copies the lifecycle's rules; while offline a board with a queued
    transition shows no actions.
15. **The hosts' session "lock" toggle becomes "Pause editing".** It only ever stopped this screen from
    changing the board; beside the real `Lock board` from the links, the old name would mislead. It is
    the board editing machine's `guarded` state.
