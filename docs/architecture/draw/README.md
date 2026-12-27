# Drawing the diagrams

`node docs/architecture/draw/draw.mjs` (or `docs/architecture/render.sh`) reads every `docs/**/*.puml` and writes the
picture next to it as an `.svg`. The PlantUML source says **what** a diagram shows; this folder decides **how it
looks**. It has no dependencies. ([ADR-0013](../../adr/0013-diagrams-as-code.md))

| File | Does |
| --- | --- |
| `parse.mjs` | Reads the PlantUML the sources use, and refuses a line it does not know rather than leave it out |
| `layout.mjs` | Places boxes in rows and routes the lines between them |
| `boxes.mjs` | C4 views and the overview, states, and classes |
| `sequence.mjs` | Sequences: numbered steps, cut into panels when there are many participants |
| `modules.mjs` | Spring Modulith's diagrams: one module, the overview, and the complete map as a grid |
| `svg.mjs` | Colors, icons, cards, lines, and the page. Change the look here |
| `text.mjs` | Measures and wraps text the same way on every machine |

- **More than 11 labels** in a C4 view become numbers, with a key below the picture.
- **An option nobody has built yet** is dashed: `$tags="option"` on a C4 box and its line, or `#FFFFFF;line.dashed` and `..>`.
- **A view** shows part of a larger diagram: `!include whole.puml`, `remove *`, then `restore <box>` for each box.
- **A PlantUML feature no source has used yet** needs a line in `parse.mjs`, and usually a shape in the file that draws it.
