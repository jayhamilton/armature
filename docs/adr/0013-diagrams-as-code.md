# 13. Diagrams as code: C4-PlantUML with a stale SVG check

## Status

Accepted (recorded in INC-00b; decided in the plan, "Diagram conventions")

## Context and Problem Statement

Increment reports are read before diffs (the plan's guardrail 7), so diagrams must be current and
reviewable. Hand drawn diagrams drift silently.

## Decision Drivers

- Diagrams reviewable as text in pull requests.
- One toolchain for C4, sequences, and the Spring Modulith Documenter output.
- Readable on GitHub without a build step.
- Drift fails the build.

## Considered Options

- C4-PlantUML and PlantUML sources, SVG committed next to each source, CI stale check.
- Structurizr DSL.
- Mermaid.
- Hand drawn diagrams.

## Decision Outcome

Chosen option: "C4-PlantUML with committed SVGs," because the Modulith Documenter already emits
C4-PlantUML, sequences use the same tool, and committed SVGs render anywhere.

### Consequences

- `docs/architecture/render.sh` draws every `docs/**/*.puml` with the program in `docs/architecture/draw`, which needs
  Node and no package. The sources stay PlantUML, and `check-svg.sh` has the pinned, checksum verified PlantUML jar
  confirm that each one is valid. (Changed 2026-12-27: PlantUML used to draw them too. Its layout, boxes, and figures
  could be recolored but not made presentable, which the owner asked for.)
- `docs/architecture/check-svg.sh` (run by the Docs workflow) fails on a stale, missing, or orphaned SVG, and on one no
  page shows. The drawings do not depend on a machine's fonts, so it compares them byte for byte.
- The project maintains that program. It refuses a PlantUML line it does not know, so nothing is left out quietly; the
  first use of a new PlantUML feature needs a change to it.
- State diagrams are generated from the XState machine or JSON lifecycle definition (ADR-0006).
- Every diagram element maps to a real package, module, or deployable; target views say so.

## More Information

`docs/plan/armature-plan.md`, "Diagram conventions". Implemented in INC-00b.
