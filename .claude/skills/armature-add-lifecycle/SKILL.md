---
name: armature-add-lifecycle
description: Add a lifecycle transition (or a state) to an Armature resource end to end, the way the board lifecycle works since INC-02 (State pattern, permission, POST sub resource, HAL link, domain event, schema, help page, host control). Use when a resource needs a new state or a new action that moves it between states.
---

# Add a lifecycle transition

A transition is only done when the server enforces it, offers it as a link, announces it as an
event, and every host shows it from that link alone. The board lifecycle (INC-02a to INC-02c) is the
worked example; follow it file by file.

## First, check you need one

A transition changes what may be done to a resource (lock, publish, archive). A change of a value
that changes no rule is a `PATCH` of an editable attribute, not a transition. Read
`docs/architecture/state/board-lifecycle.svg` and `.work/specs/SPEC-INC-02.md` first.

## Steps

1. **State.** In `backend/src/main/java/com/addf/backend/armature/board/BoardState.java` add the operation (refused by default), override
   it in each state that allows it, and list it in that state's `allowedEvents()`. A new state is a new
   record in `permits` and in `BoardLifecycle.STATES`; override `editable()` if it refuses edits.
   `BoardLifecycleTest` checks states and events agree.
2. **Event.** Add the `BoardEvent` constant with the operation, the permission it needs (an existing
   `Permission`, or a new one added to the role matrix in `docs/security/permissions.md` and its
   `AuthorizationMatrixTest`), and its domain event record's constructor.
3. **Domain event.** A record implementing `BoardLifecycleEvent`, marked `@DomainEvent`, with
   `TYPE = "dev.armature.board.<past tense>"`; its JSON Schema in `contracts/events/` and a catalog
   page in `docs/api/events/`. `BoardEventContractTest` fails until both exist.
4. **Resource and link.** The controller's transition path pattern lists the new name;
   `BoardLinks` offers `arm:<name>` from `BoardEvent.relation()` automatically. Add the relation's
   page in `docs/help/relations/<name>.md` and its row in `docs/api/link-relations.md`.
5. **Diagram.** Run `./mvnw test -Dtest=BoardLifecycleDiagramTest -Dlifecycle.write=true`, then
   `docs/architecture/render.sh`; never edit `board-lifecycle.puml` by hand.
6. **Core.** Add the name to `TRANSITIONS` in `web/packages/core/src/boards/board-actions.ts`. The
   change kind, `BoardSync.transition`, and the board editing machine need nothing else. Teach the
   fake server (`fake-board-server.test-support.ts`, `LIFECYCLE`) so core's tests and the
   conformance suite can use it.
7. **Board bar.** Add a row to `TRANSITION_COMMANDS` in `web/packages/core/src/boards/board-commands.ts`:
   a label written as an action ("Lock board"), a short label for its button, and a Material icon. Give
   it a `confirm` if it cannot be undone, and list it in `NEXT_STEPS` only if it is the likely next step.
   Name a new state in `STATE_NAMES`. The hosts need nothing: both draw what `boardCommands` answers,
   and the board's links decide whether it shows.
8. **Tests.** A backend API test (the transition, its refusal with remedies, a Viewer without it), a
   core test in `board-transitions.test.ts`, and a conformance scenario in
   `web/conformance/tests/links.spec.ts` by role and name only.

## Never

- Copy the lifecycle's rules into a client: no `if (state === 'LOCKED')` in core or a host.
- Change a state with `PATCH`: transitions are `POST /board/{id}/{name}` with `If-Match`.
- Edit a published event schema in place: a breaking change is a new `type` with a version suffix.
