# State diagrams

Lifecycles decide which links a client sees, so their diagrams show exactly what a person or agent can do with a board or capability in each state.

Generated from the XState machine or the JSON lifecycle definition, never drawn by hand ([ADR-0006](../../adr/0006-state-pattern-lifecycles.md), [ADR-0013](../../adr/0013-diagrams-as-code.md)). The board lifecycle's diagram is written by `BoardLifecycleDiagramTest` from `BoardLifecycle` itself, so the build fails when the two disagree.

Select a picture to open it at full size.

- [Board lifecycle](#board-lifecycle)
- [Board editing](#board-editing)
- [Board composition](#board-composition)
- [Pinned answer](#pinned-answer)
- [Capability](#capability)
- [A2A task](#a2a-task)
- [Assistant run](#assistant-run)

## Board lifecycle

A board's states, the events between them, the permission each event needs, and which states can be changed.

[![Board lifecycle](board-lifecycle.svg)](board-lifecycle.svg)

Since INC-02a. Source: [`board-lifecycle.puml`](board-lifecycle.puml).

## Board editing

Whether a person can change a board on screen, from the actions its links offer, with the screen's own guard and a transition waiting for the server; written from the XState machine by `board-editing-diagram.test.ts`.

[![Board editing](board-editing.svg)](board-editing.svg)

Since INC-02c1. Source: [`board-editing.puml`](board-editing.puml).

## Board composition

A proposal from the assistant: proposed, then applied, rejected, or undone; written by `BoardCompositionLifecycleTest`.

[![Board composition](board-composition.svg)](board-composition.svg)

Since INC-03a1. Source: [`board-composition.puml`](board-composition.puml).

## Pinned answer

An answer pinned to a board: fresh, stale when its data may have changed, refreshing, then fresh or failed; written by `PinnedAnswerLifecycleTest`.

[![Pinned answer](pinned-answer.svg)](pinned-answer.svg)

Since INC-05b. Source: [`pinned-answer.puml`](pinned-answer.puml).

## Capability

A service registered by its manifest: discovered, validated, inactive, then activating, active, or failed; disabled and enabled by an administrator; written by `CapabilityLifecycleTest`.

[![Capability](capability.svg)](capability.svg)

Since INC-06a. Source: [`capability.puml`](capability.puml).

## A2A task

A peer agent's task: submitted, working, then completed with artifacts, failed with the problem's slug and help link, or canceled; written by `A2aTaskStatesTest` from the executor's list of moves.

[![A2A task](a2a-task.svg)](a2a-task.svg)

Since INC-08e. Source: [`a2a-task.puml`](a2a-task.puml).

## Assistant run

One chat turn in the assistant panel, driven by the turn's AG-UI events, so the panel shows thinking, replying, or a failure; written by `assistant-run-machine.test.ts`.

[![Assistant run](assistant-run.svg)](assistant-run.svg)

Since INC-03d. Source: [`assistant-run.puml`](assistant-run.puml).
