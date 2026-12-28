# INC-17b: Appearance and themes in both hosts

Spec: [`.work/specs/SPEC-INC-17.md`](../../.work/specs/SPEC-INC-17.md). Branch: `inc/17b-appearance`.

## 1. Goal and vision link

A person chooses how the whole app looks. This part makes the themes from 17a real in the React and Angular hosts.

## 2. What was built

- **Appearance** in the account menu, in place of *Switch to dark mode* and *Switch to light mode*. It opens a dialog
  with the five themes, each with a small picture drawn in its own colors (page, top bar, first chart colors), its
  name, and one line about it. A theme takes effect as soon as it is picked. One stylesheet for both hosts,
  `web/hosts/appearance.css`.
- **The theme on screen,** in both hosts' `ThemeService`: the theme's values go onto `<body>` as the `--app-*`
  variables (they win over `look.css`, which stays as the first paint), `data-theme` names it, and `dark-theme`
  follows its mode, so every rule and picture that follows dark mode keeps working. `isDark$` is now worked out from
  the theme.
- **The browser remembers the choice** as `armatureTheme`. A browser that set dark mode before themes starts in
  Armature dark or Armature light to match; one that never chose starts in Armature dark, the default.
- **MUI** builds its theme from the chosen theme's values (`getTheme(theme)`).
- **Angular Material:** the 57 component tokens whose compiled value is the primary color, and the 13 whose value is
  the color on top of it, now point at `--app-brand` and `--app-brand-contrast`, so buttons, focus rings, toggles,
  tabs, and progress bars take the theme's color.
- **The logo** is drawn inline in `--app-logo`: white on a dark top bar, the theme's own color on Light's and
  Corporate's white one.
- **Cards' corners** follow `--app-card-radius` (4 pixels in Corporate, 16 in Light), and so do the ghost and the drop
  slot while a gadget is moved.
- **Charts** draw again when `data-theme` changes, as they did for dark mode.

## 3. Diagrams changed

None.

## 4. Decisions

- **A dialog, not a side panel.** Appearance is chosen rarely, and the account menu already opens dialogs.
- **The variables go on `<body>`, not `<html>`,** because `look.css` sets the dark values on `.dark-theme`, which is
  `<body>`; values on `<html>` would lose to them.
- **Errors keep one color per mode** in MUI, as in `look.css`.
- **A brand new browser starts in Armature dark,** the default the owner approved, where it used to start light.

## 5. Evidence

- `@armature/elements`: 35 tests pass. Both hosts build.
- Conformance, both hosts: `theme.spec.ts` is new (the five choices and the default; Corporate's top bar, corners,
  and logo; Cosmic's colors after a reload; a browser that chose light mode before themes). `toolbar.spec.ts` checks
  Appearance in the account menu, and `gadget-card.spec.ts` checks that a chart is drawn again in a new theme.
- The guide's picture of the account menu now shows the Appearance dialog; it is taken again in 17d.

## 6. Not done and why

- The theme is kept in the browser only; 17c saves it with the person.
- The user guide does not describe themes yet: 17d.
- The sign in pages keep following the device's light or dark setting: no person is known there yet.

## 7. Next part's entry criteria

None.
