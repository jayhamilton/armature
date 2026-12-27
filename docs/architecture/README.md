# Architecture

Architecture documentation lets a reviewer check each increment against the vision by reading
diagrams and decisions rather than diffs (the plan's guardrail 7).

[![Armature at a glance](c4/overview.svg)](c4/overview.svg)

| Directory or file | Contents |
| --- | --- |
| [`c4/`](c4/README.md) | C4 context and container views, current and target |
| [`sequences/`](sequences/README.md) | PlantUML sequences per user visible scenario |
| [`state/`](state/README.md) | State diagrams generated from lifecycle definitions |
| [`modules/`](modules/README.md) | Spring Modulith module diagrams and canvases |
| [`dependency-audit.md`](dependency-audit.md) | A verdict for every direct dependency under ADR-0005 |
| [`draw/`](draw/README.md) | The program that draws the SVGs: their colors, icons, layout, and type |
| `render.sh`, `check-svg.sh`, `plantuml.sh` | Render diagrams and check that committed SVGs are current and shown on a page |

The sources are PlantUML; the pictures are drawn from them by [`draw/`](draw/README.md), which needs only Node. The check
also asks PlantUML whether each source is valid: that needs Java 17 or later on the path (or `JAVA_HOME`), and
downloads a pinned PlantUML jar into `.cache/plantuml/` on first use.
