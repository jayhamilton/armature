# INC-02b: Board events

Spec: [`.work/specs/SPEC-INC-02.md`](../../.work/specs/SPEC-INC-02.md), the INC-02b section, with
decisions 7 to 11 taken under [ADR-0025](../adr/0025-increments-proceed-without-approval.md).
Branch: `inc/02b-board-events`, from `main` at `2d5292a` (INC-02a merged, PR #23).

## 1. Goal and vision link

Make every board transition a fact other modules can react to, recorded durably and shaped so that
adopting Kafka later changes configuration, not domain code (plan, "Events and pub/sub"). Serves
**No assumptions**: a module learns that a board was locked from the event the lock raised, not by
polling or by the board module calling it.

## 2. What was built

| Piece | Contents |
| --- | --- |
| Events | `BoardPublished`, `BoardDiscarded`, `BoardLocked`, `BoardUnlocked`, `BoardArchived`: records marked with jMolecules `@DomainEvent`, under one sealed `BoardLifecycleEvent` carrying `id`, `time`, `subject` (the board), `organization`, `actor`, `from`, `to`, `boardVersion`, a stable `type` such as `dev.armature.board.locked`, and schema version 1 |
| Raising | Each `BoardEvent` names its record's constructor, so a new transition cannot forget its event. `BoardService.transition` is `@Transactional` and publishes the event after the save; a refused or stale transition publishes nothing |
| Registry | `spring-modulith-starter-jdbc` on the `postgres` profile: a publication per transactional listener, written in the transition's transaction and completed when the listener has run. Flyway `V5` creates its table |
| In memory profile | `SynchronizationOnlyTransactionManager`, so after commit listeners run the same way without a database; Modulith's registry is turned off there |
| Contracts | One JSON Schema per event in `contracts/events/`; `BoardEventContractTest` checks every transition's event against its schema |
| Catalog | `docs/api/events/`: an index with the CloudEvents mapping and the evolution rules, and a page per event |

## 3. Diagrams changed

- The sequence [lock a board](../architecture/sequences/lock-a-board.svg) now shows `BoardLocked`
  published and recorded in the registry.
- The board module's documentation (`module-board.adoc`) lists the five published events, regenerated
  by `ModuleDocumentationTest`.

## 4. Decisions

Decisions 7 to 11 in the spec: events say who and what changed, not the whole board; both profiles run
transitions in a transaction; Flyway owns the registry's table and completed publications are kept;
the registry records a publication per listener, so 02b proves recording with a test listener; no JSON
Schema validator is added yet.

## 5. Evidence

- `BoardEventsTest` (3): publish, lock, unlock, and archive raise exactly four events, in order, with
  the board's id, both states, and versions 2 to 5, each with its own id; discarding raises
  `BoardDiscarded`; a refused transition (409), a stale one (412), and one by someone who cannot see the
  board (404) raise nothing.
- `BoardEventPublicationTest` (PostgreSQL in a container): two transitions leave two completed rows in
  `event_publication` for the test's listener, the second a `BoardLocked` from `PUBLISHED` to `LOCKED`.
- `BoardEventContractTest` (5): each event's JSON has exactly its schema's properties, all required.
- Full backend suite: all passing. `check-svg.sh`: all 30 diagrams up to date.
- GitHub checks: on the pull request.

## 6. Not done and why

- **Production listeners:** none needs board events yet. The first are stale pinned answers (INC-05)
  and the `/hub` subscription resource (INC-09); until a module listens, the registry records nothing.
- **The AsyncAPI document and its CI check, and a JSON Schema validator:** with INC-09, the first
  channel that leaves the process (decision 11).
- **Removing completed publications:** they are kept, Modulith's default, until their volume matters.
- **Events for other changes** (`GadgetInstanceAdded` and the rest): with the consumers that need them.

## 7. Next increment's entry criteria

INC-02c starts from this merge: the backend's links and transitions are complete, so the hosts can
render lock, publish, remove, and configure from `_links` and queue transitions in the sync engine.

Size: about 1,160 changed lines (Java 240, tests 230, schemas 250, catalog and docs 290, spec and this
report 150), under the 1,500 guideline.
