# State diagrams

Lifecycles decide which links a client sees, so their diagrams show exactly what a person or agent can do with a board or capability in each state.

Generated from the XState machine or the JSON lifecycle definition, never drawn by hand ([ADR-0006](../../adr/0006-state-pattern-lifecycles.md), [ADR-0013](../../adr/0013-diagrams-as-code.md)). The board lifecycle's diagram is written by `BoardLifecycleDiagramTest` from `BoardLifecycle` itself, so the build fails when the two disagree.

| Lifecycle | Shows | Since |
| --- | --- | --- |
| [Board lifecycle](board-lifecycle.svg) ([source](board-lifecycle.puml)) | A board's states, the events between them, the permission each event needs, and which states can be changed | INC-02a |
