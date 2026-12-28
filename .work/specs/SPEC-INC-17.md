# SPEC-INC-17: Color palettes for a board

Status: **a plan, asked for by the owner on 2026-12-28** ("Layout a plan to support multiple color palettes and offer
that as a board config option"). Nothing is built until the owner answers the open questions at the end.

## Goal and vision outcome

**Deliver anywhere.** The person who owns a board chooses the colors its gadgets are drawn in, from a short list of
palettes that are all readable in light and dark mode and by people who see colors differently. A board that nobody
changes looks exactly as it does today.

## How color works today

- `web/hosts/look.css` (INC-16a) declares five subject colors, `--app-subject-1` to `--app-subject-5`, once for the
  light theme on `:root` and once for `.dark-theme` on `<body>`.
- `gadgetLook` in `@armature/elements` (INC-16b) gives each gadget one of the five from a hash of its title, as
  `--app-subject` on its card. A Statistic's *Theme* overrides it: `success` is `--app-subject-4`, `warning` is
  `--app-subject-2`, `info` is `--app-subject-1`, `danger` is `--app-error`.
- `ChartElement.look()` reads the five, plus text, line, and surface colors, with `getComputedStyle`, because a canvas
  cannot read CSS. It draws again when `<body>`'s class changes (dark mode). A chart of several things uses the five in
  order, then the same five fainter (`chart-config.ts`). `PALETTE` in `chart-config.ts` repeats the light five for pages
  with no Armature look.
- The five were checked when they were chosen: neighbors in the order differ by at least 9.9 (OKLab, times 100) for
  people who see colors differently. Gold has less than 3 to 1 contrast on white, so names stand beside every mark.
- Board options a person sets live on the board as `BoardDetails` (`title`, `description`, `icon`, `contentWidth`),
  are listed in `BOARD_EDITABLE`, sync through the local copy with `PATCH` and `If-Match`, and are chosen in the
  **Board Layouts** panel (*Board width*). `compose_board` keeps the icon and width it does not set.
- The app's chrome (the deep blue top bar, the brand blue of buttons, the indigo logo) is separate from the subject
  colors.

## What a palette is

```json
{
  "id": "colorblind",
  "displayName": "Color-blind safe",
  "light": ["#0072b2", "#e69f00", "#009e73", "#d55e00", "#cc79a7"],
  "dark":  ["#56b4e9", "#e69f00", "#2bbf8f", "#f07c3a", "#e3a0c6"]
}
```

- **Five series colors, in order, for light and for dark.** Five keeps `gadgetLook`'s hash and `SUBJECTS`, so a gadget
  keeps its place in the order when the palette changes.
- **Only the gadgets' colors.** The top bar, buttons, text, lines, and error and success colors stay the app's own.
- **Status colors are not part of a palette.** Today a green Statistic means `--app-subject-4`, which would turn
  orange red in another palette. Part a gives the Statistic's themes their own names (`--app-status-good`,
  `--app-status-warning`, `--app-status-bad`, `--app-status-info`), set once in `look.css`, so *success* stays green
  whatever the palette.

## Built in palettes

Candidate values, checked with the script in part a. "Contrast" is against the card's surface (white, and `#191c1d`
in dark mode). "Neighbors" is the smallest OKLab difference, times 100, between colors next to each other in the
order, for protan, deutan, and tritan vision; the target is 8 or more.

| Id | Name | Light | Dark | Contrast light, dark | Neighbors |
| --- | --- | --- | --- | --- | --- |
| `armature` | Armature (default, today's) | `#1a73e8 #e2631a #9345c4 #0f9a6c #efa80f` | `#6db1ff #ff9f61 #d29bf7 #4fd6a4 #fcc94f` | 2.0 to 5.4, 7.7 to 11.1 | 9.4 |
| `colorblind` | Color-blind safe (Okabe and Ito) | `#0072b2 #e69f00 #009e73 #d55e00 #cc79a7` | `#56b4e9 #e69f00 #2bbf8f #f07c3a #e3a0c6` | 2.3 to 5.2, 6.2 to 8.3 | 10.7 |
| `indigo` | Indigo (the logo's) | `#3949ab #ef6c00 #00897b #9e9d24 #d81b60` | `#9fa8ff #ffa25c #4dd0c1 #d4e157 #ff80ab` | 2.9 to 7.7, 7.3 to 12.0 | 11.7 |
| `contrast` | High contrast | `#0b3d91 #c24100 #7b1fa2 #007a5a #7a5c00` | `#a8cdff #ffab73 #e7b6ff #5ee6b8 #ffd966` | 5.2 to 10.0, 9.2 to 12.5 | 9.1 |

The dark colors of *Color-blind safe* are Okabe and Ito's set made lighter for a dark card. *High contrast* is the only
one where every mark reaches 3 to 1 on its own; in the others, names beside the marks carry the meaning, as today.

## Where the choice lives

- **A board detail, `palette`,** next to `contentWidth`: the palette's id, or absent for `armature`. One choice per
  board, so every chart on it reads as one system.
- **No choice per gadget.** The Statistic's *Theme* stays the one color a person picks for a single gadget.
- **Not for the organization, yet.** An organization default can come later without changing boards.

## How it flows

1. **One catalog file,** `contracts/palettes/palettes.json`, holds the built in palettes. Core imports it; the backend
   reads a copy from its classpath, and a test fails when the two differ.
2. **Core** gets a `PaletteRegistry` keyed by id (a registry, not a `switch`, per the Open/Closed rule), with the built
   ins and any a capability contributes, `paletteOf(board)` (falls back to `armature` for an absent or unknown id), and
   `paletteStyle(palette)`, which gives the CSS variables `--palette-light-1` to `-5` and `--palette-dark-1` to `-5`.
3. **The hosts** put those variables, and `data-palette="<id>"`, on the board's grid element. `look.css` maps them,
   once for both hosts:
   `[data-palette] { --app-subject-1: var(--palette-light-1); ... }` and
   `.dark-theme [data-palette] { --app-subject-1: var(--palette-dark-1); ... }`.
   Only the board changes; the top bar and side panels keep the app's colors.
4. **The elements** need no new input: cards already use `--app-subject`, and `ChartElement` already reads the five.
   It also watches its board's `data-palette` and `style`, so a new choice draws the charts again, as dark mode does.
   The ghost a host shows while a gadget is moved (`gadget-still.ts`) must match too; the conformance scenario checks it.
5. **The backend** adds `palette` to `BoardDetails`, `BOARD_EDITABLE`, the representations, and a nullable column
   (`V19__board_palette.sql`). A write with an id the catalog does not know is refused as `invalid-request` with a
   field problem at `/palette`, which is an existing problem type, so no new help page is needed. A change is an
   ordinary board edit: it needs `If-Match`, raises the version and the ETag, and is in the audit trail.
6. **The OpenAPI description** gains the field on `Board`, `BoardCreate`, and the PATCH bodies, regenerated and
   committed as ADR-0034 says, with an enum note pointing at the catalog rather than a fixed enum (capabilities add ids).
7. **The assistant:** `compose_board` keeps the board's palette when it reshapes a board, as it keeps the icon and
   width, and gets an optional `palette` parameter whose description lists the ids, so "make this board color-blind
   friendly" becomes a proposal the person can apply and undo. `navigate_boards` shows the field with no change.
8. **A2A and digests:** a board artifact carries the field. Channel digests and the backend's MCP App pages keep
   their own look, as INC-16b decided.

## Capabilities that bring palettes

A manifest may contribute `contributes.palettes`, each with an id under the capability's own (`billing.statement`),
a display name, and five light and five dark colors written as `#rrggbb`. The schema refuses any other shape. The
picker lists them under the built ins with the capability's name. When the capability is disabled or removed, a board
that used one is drawn with `armature` and the panel says its palette is no longer available; the id stays on the
board, so the colors come back if the capability does.

## Checks for readability

`palettes.test.ts` in core computes, for every palette in the catalog and for any contributed palette at registration:
contrast against the light and dark card surfaces, and OKLab differences between neighbors under simulated protan,
deutan, and tritan vision. A built in palette that misses the neighbor target fails the build. A contributed one is
accepted but marked *may be hard to tell apart* in the picker (see question 5).

## Existing boards

Nothing changes for them: the column is empty, the local copy in IndexedDB has no field, and both mean `armature`. A
host that does not know the field yet keeps it, because the local copy keeps exactly what the server sends.

## Parts

| Part | What | Visible change |
| --- | --- | --- |
| 17a | Status colors apart from subject colors (Statistic themes); the catalog file, `PaletteRegistry`, `paletteStyle`, the readability checks; `look.css` mapping; charts drawn again when the palette changes | None |
| 17b | Backend: `palette` on the board, migration, validation against the catalog, OpenAPI, `.http` file, composition keeps it; core's board resources and sync carry it | None in the hosts |
| 17c | Both hosts: a **Colors** section in the **Board Layouts** panel under *Board width*, one button per palette showing its five colors and name, pressed for the current one; the board drawn in it; the conformance scenario; the user guide | A person picks a palette |
| 17d | The assistant: `compose_board`'s optional `palette`; the help page for it | "Use the color-blind safe colors" works |
| 17e | Capabilities: `contributes.palettes` in the schema and registry, the backend catalog, the picker group, the fallback when removed; an example manifest | A capability adds a palette |

Each part is one branch and pull request, merged on green checks, with its report in `docs/increments/INC-17x.md`.

## Tests

- **Core:** the registry, the fallback for an absent or unknown id, `paletteStyle`, the readability checks, and the
  catalog matching the backend's copy.
- **Elements:** a Statistic's themes keep their colors under every palette; a chart draws again when its board's
  palette changes, and in dark mode with a palette.
- **Backend:** `BoardDetails` validation, PATCH round trip with ETag, the migration, composition keeping the palette,
  the authorization matrix unchanged (a reader cannot change it), and the generated OpenAPI drift check.
- **Conformance, both hosts:** `palette.spec.ts` (tagged `@look`): the panel offers the four; choosing one changes the
  charts' colors and the cards' tint; it survives a reload and appears in a second browser; dark mode with a palette;
  a board with no palette looks as before (the existing pictures do not change).
- No test needs a model: the assistant part is tested with the fake model, as today.

## Docs

- User guide: *Change a board's layout* gains *Choose a board's colors*; *Boards and gadgets* mentions it; the
  Statistic's page says its theme keeps its meaning under any palette; pictures taken again.
- Extension docs: `contributes.palettes` in the manifest reference and the contribution point catalog.
- Developer guide: *Add a palette*, and where the colors come from (catalog, CSS variables, chart look).
- ADR-0040: *A palette is a board detail drawn through CSS variables.*

## Out of scope

The app's chrome and brand colors, palettes typed in by a person, more than five colors, a palette per gadget, an
organization default, and the backend's MCP App pages.

## Open questions for the owner

1. **Which palettes to start with?** Recommended: the four above, Armature (default), Color-blind safe, Indigo, and
   High contrast.
2. **Should a single gadget be able to use a different palette?** Recommended: no. The Statistic's *Theme* already
   covers one figure, and one palette per board keeps its charts comparable.
3. **Should the palette also change the top bar and buttons?** Recommended: no, only the gadgets, so the app stays
   recognizable and the logo stays readable.
4. **Should an organization be able to set a default palette for new boards?** Recommended: not now; it can be added
   later without changing boards.
5. **May capabilities bring their own palettes, and what if one fails the readability check?** Recommended: yes, as the
   last part, accepted with a *may be hard to tell apart* note in the picker rather than refused, because a company's
   own colors are often the reason to add one.
