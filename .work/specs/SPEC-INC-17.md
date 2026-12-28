# SPEC-INC-17: Themes for the whole app

Status: **a plan, asked for by the owner on 2026-12-28.** The first request was color palettes as a board option. After
reviewing the ngx-admin themes and mockups of both, the owner chose whole themes ("Mock up whole themes", then "Rewrite
as themes"). Nothing is built until the owner answers the open questions at the end.

Mockups: the *Armature themes* canvas on claude.ai, linked from PR 125.

## Goal and vision outcome

**Deliver anywhere.** A person chooses how Armature looks: the top bar, logo, cards, panels, and chart colors change
together, so every board reads as one system. Green, orange, and red keep their meaning in every theme. Someone who
chooses nothing sees exactly what they see today.

## How color works today

- `web/hosts/look.css` (INC-16a) declares every color the hosts draw with as `--app-*` variables: brand, the top bar,
  page and card surfaces, text, lines, error and success, and five subject colors `--app-subject-1` to `-5`. It has
  two sets, light on `:root` and dark on `.dark-theme`, which the hosts toggle on `<body>`.
- Dark mode is a per browser setting: both hosts' `ThemeService` keep `isDarkTheme` in `localStorage`.
- Each component library repeats the values: MUI's `getTheme(isDark)` in `web/hosts/react/src/theme.ts`, and Angular
  Material's generated palettes in `theme-colors.scss` with `mat.define-theme` for light and dark in `styles.scss`.
  Some Material component tokens already point at `--app-*` variables.
- `gadgetLook` (INC-16b) gives each gadget a subject color from a hash of its title. A Statistic's *Theme* overrides
  it: `success` is `--app-subject-4`, `warning` is `--app-subject-2`, `info` is `--app-subject-1`, `danger` is
  `--app-error`.
- `ChartElement.look()` reads the subject, text, line, and surface colors with `getComputedStyle` (a canvas cannot read
  CSS) and draws again when `<body>`'s class changes.
- The backend's sign in pages repeat the light and dark values; the help site and the backend's MCP App pages have
  their own look.

## What a theme is

```json
{
  "id": "cosmic",
  "displayName": "Cosmic",
  "description": "Deep indigo with violet",
  "mode": "dark",
  "tokens": {
    "brand": "#a16eff", "brand-ink": "#c4a3ff", "brand-tint": "rgba(161, 110, 255, 0.14)",
    "bar": "#252547", "bar-text": "#ffffff", "bar-text-quiet": "#b4b4db", "bar-mark": "#a16eff", "logo": "#c4a3ff",
    "background": "#1b1b38", "surface": "#252547", "text": "#ffffff", "text-secondary": "#b4b4db",
    "subject-1": "#a16eff", "subject-2": "#ffd36b", "subject-3": "#42aaff", "subject-4": "#ff9a52", "subject-5": "#00d68f",
    "card-radius": "14px", "card-shadow": "0 0 0 1px var(--app-border), 0 8px 24px rgba(10, 10, 40, 0.35)"
  }
}
```

(Shortened: a theme gives every token that `THEME_TOKENS` in core lists; `contracts/themes/themes.json` has them all.)

- **One theme, one mode.** A theme is light or dark. Armature itself comes as two themes, *Armature dark* and *Armature
  light*, which are today's two looks. Dark mode as a switch goes away; picking a theme picks its mode.
- **Every `--app-*` variable a host draws with,** so a theme can restyle the whole frame, not only the gadgets.
- **Status colors are not part of a theme.** Today a green Statistic means `--app-subject-4`. Part a gives the
  Statistic's themes their own variables (`--app-status-good`, `-warning`, `-bad`, `-info`) and `look.css` sets them
  once for light and once for dark, so *Success* is the same green in every light theme and every dark one.

## Built in themes

| Id | Name | Mode | Character | Chart colors (in order) |
| --- | --- | --- | --- | --- |
| `armature-dark` | Armature dark (default) | dark | Today's dark look | `#6db1ff #ff9f61 #d29bf7 #4fd6a4 #fcc94f` |
| `armature-light` | Armature light | light | Today's light look | `#1a73e8 #e2631a #9345c4 #0f9a6c #efa80f` |
| `light` | Light | light | White top bar, soft shadows, bright blue | `#3366ff #e0a100 #00a37a #8f5cf5 #ff8a3d` |
| `corporate` | Corporate | light | Flat, quiet, thin lines, square corners | `#1f4e79 #b7791f #6b46c1 #2f855a #c05621` |
| `cosmic` | Cosmic | dark | Deep indigo with violet | `#a16eff #ffd36b #42aaff #ff9a52 #00d68f` |

The chart colors were ordered so neighbors stay apart for people who see colors differently: the smallest OKLab
difference between neighbors, times 100, under simulated protan, deutan, and tritan vision, is 9.4, 9.4, 11.4, 8.8,
and 8.8 (the target is 8). The styling is Armature's own; ngx-admin was a reference for the idea, not a source.

## Where the choice lives

- **Each person chooses one theme for the whole app,** in an **Appearance** panel opened from the top bar's menu, in
  place of today's dark mode switch. Every board matches, and moving between board tabs never changes the frame.
- **Saved with the person, not the browser,** so the theme follows them from laptop to phone like their boards do. The
  browser keeps a copy so the first paint is already in the right theme.
- **No theme per board.** The mockups showed it as an option; it makes the top bar change color as you move between
  tabs, and one board looks different from the ones beside it.
- **Not for the organization, yet.** An organization default for people who have chosen nothing can come later.

## How it flows

1. **One catalog file,** `contracts/themes/themes.json`, holds the built in themes. Core imports it; the backend
   reads a copy from its classpath, and a test fails when the two differ.
2. **Core** gets a `ThemeRegistry` keyed by id (a registry, not a `switch`), `themeOf(id)` (falls back to
   `armature-dark` for an absent or unknown id), and `themeStyle(theme)`, which gives the theme's tokens as `--app-*`
   variables.
3. **The hosts** set those variables on `<html>`, set `data-theme="<id>"` on it, and keep `dark-theme` on `<body>` in
   step with the theme's mode, so every `.dark-theme` rule and the status colors keep working. `look.css` stays as the
   fallback for the first paint and for pages with no theme, and a test checks it against the two Armature themes.
4. **The component libraries:** React builds MUI's theme from the chosen theme's tokens at runtime (`getTheme(theme)`
   in place of `getTheme(isDark)`). Angular keeps the compiled light and dark Material themes for structure, and the
   Material component color tokens that do not yet point at `--app-*` variables are pointed at them, so the theme's
   variables restyle Material too.
5. **The elements** need no new input: cards use `--app-subject` and `--app-status-*`, and `ChartElement` reads the
   variables. It also watches `<html>`'s `data-theme`, so a new theme draws the charts again, as dark mode does now.
6. **The backend** adds the person's appearance, `GET` and `PUT /appearance/me` (as `/notificationPreference/me`
   works), stored per person with a Flyway migration (`V19__appearance.sql`). A theme id the catalog does not know is
   refused as `invalid-request` with a field problem at `/theme`, an existing problem type. The OpenAPI description is
   regenerated and committed (ADR-0034).
7. **Moving from today's switch:** a browser with `isDarkTheme` set and no saved appearance starts in *Armature dark*
   or *Armature light* to match, and saves that the first time the person is signed in.
8. **Left as they are:** the sign in pages (no person is known yet), the help site, the backend's MCP App pages, and
   channel digests.

## Checks for readability

`themes.test.ts` in core checks every theme in the catalog: text and secondary text against the background and the
surface at 4.5 to 1, top bar text against the top bar at 4.5 to 1, brand ink on the brand tint at 4.5 to 1, and the
chart colors' neighbors under simulated color vision at 8 or more. A theme that fails any of them fails the build.

## Existing people and boards

Boards do not change: a theme is the person's, not the board's. Someone who never chooses keeps today's look: their
dark mode setting picks *Armature dark* or *Armature light*.

## Parts

| Part | What | Visible change |
| --- | --- | --- |
| 17a | Status colors apart from subject colors (Statistic themes); the catalog file with the five themes, `ThemeRegistry`, `themeStyle`, the readability checks; `look.css` checked against the Armature themes | None |
| 17b | Both hosts: themes applied at runtime, including MUI and Angular Material; the **Appearance** panel in place of the dark mode switch, kept in the browser; moving from `isDarkTheme`; charts drawn again on a new theme; the conformance scenario | A person picks a theme |
| 17c | Backend: `/appearance/me`, migration, validation against the catalog, OpenAPI, `.http` file; core and both hosts save and load it, so it follows the person | The theme follows the person |
| 17d | The user guide and developer guide pages, and the guide's pictures, which stay in *Armature dark* | Docs |

Each part is one branch and pull request, merged on green checks, with its report in `docs/increments/INC-17x.md`.

## Tests

- **Core:** the registry, the fallback, `themeStyle`, the readability checks, and the catalog matching the backend's
  copy.
- **Elements:** a Statistic's themes keep their colors in every theme; a chart draws again when the theme changes.
- **Hosts, both:** `theme.spec.ts` (tagged `@look`): Appearance offers the five; choosing one changes the top bar, the
  cards, a dialog, and the charts; it survives a reload; a browser with `isDarkTheme` starts in the matching Armature
  theme; nobody's choice changes today's pictures.
- **Backend:** `/appearance/me` round trip, one person cannot read or change another's, an unknown id is refused, the
  migration, and the generated OpenAPI drift check.
- No test needs a model.

## Docs

- User guide: a new *Choose a theme* task page; *Armature at a glance* mentions it; the Statistic's page says its
  theme keeps its meaning in every theme.
- Developer guide: *Add a theme* (the catalog, the checks, how the hosts apply it).
- ADR-0040: *Themes are a person's choice, drawn through CSS variables.*

## Out of scope

A theme per board, an organization default, themes a person edits, themes brought by capabilities, following the
device's dark or light setting, and the sign in pages, help site, MCP App pages, and digests.

## Open questions for the owner

1. **Which themes to start with?** Recommended: the five above, with *Armature dark* as the default.
2. **Should a board be able to have its own theme?** Recommended: no, because the top bar would change color between
   tabs.
3. **Should the theme follow the person across devices, or stay per browser like dark mode today?** Recommended: follow
   the person (part 17c); part 17b alone gives a per browser version.
4. **Should an organization be able to set a default theme?** Recommended: not now; it can be added later.
5. **Should there be a color-blind safe option?** Recommended: yes, later, as an Appearance switch that changes only the
   chart colors to Okabe and Ito's set in any theme.
6. **Should capabilities be able to bring themes?** Recommended: not in this plan; a later increment can add it with
   the same readability checks.
