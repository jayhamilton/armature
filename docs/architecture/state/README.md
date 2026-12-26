# State diagrams

Lifecycles decide which links a client sees, so their diagrams show exactly what a person or agent can do with a board or capability in each state.

Generated from the XState machine or the JSON lifecycle definition, never drawn by hand ([ADR-0006](../../adr/0006-state-pattern-lifecycles.md), [ADR-0013](../../adr/0013-diagrams-as-code.md)). The board lifecycle's diagram is written by `BoardLifecycleDiagramTest` from `BoardLifecycle` itself, so the build fails when the two disagree.

| Lifecycle | Shows | Since |
| --- | --- | --- |
| [Board lifecycle](board-lifecycle.svg) ([source](board-lifecycle.puml)) | A board's states, the events between them, the permission each event needs, and which states can be changed | INC-02a |
| [Board editing](board-editing.svg) ([source](board-editing.puml)) | Whether a person can change a board on screen, from the actions its links offer, with the screen's own guard and a transition waiting for the server; written from the XState machine by `board-editing-diagram.test.ts` | INC-02c1 |
| [Board composition](board-composition.svg) ([source](board-composition.puml)) | A proposal from the assistant: proposed, then applied, rejected, or undone; written by `BoardCompositionLifecycleTest` | INC-03a1 |
| [Pinned answer](pinned-answer.svg) ([source](pinned-answer.puml)) | An answer pinned to a board: fresh, stale when its data may have changed, refreshing, then fresh or failed; written by `PinnedAnswerLifecycleTest` | INC-05b |
| [Capability](capability.svg) ([source](capability.puml)) | A service registered by its manifest: discovered, validated, inactive, then activating, active, or failed; disabled and enabled by an administrator; written by `CapabilityLifecycleTest` | INC-06a |
| [A2A task](a2a-task.svg) ([source](a2a-task.puml)) | A peer agent's task: submitted, working, then completed with artifacts, failed with the problem's slug and help link, or canceled; written by `A2aTaskStatesTest` from the executor's list of moves | INC-08e |
| [Assistant run](assistant-run.svg) ([source](assistant-run.puml)) | One chat turn in the assistant panel, driven by the turn's AG-UI events, so the panel shows thinking, replying, or a failure; written by `assistant-run-machine.test.ts` | INC-03d |
