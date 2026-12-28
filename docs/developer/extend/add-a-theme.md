---
title: Add a theme
description: Give Armature a new look with one entry in the theme catalog, checked for readability before it ships.
topic: task
---

# Add a theme

A theme is a whole look for the app (SPEC-INC-17): a mode, light or dark, and a value for every color and shape the
hosts draw with. Both hosts and the backend read the same catalog, so a new theme is data, not code.

## Where the colors come from

- **`contracts/themes/themes.json`** lists the themes. Each token is a CSS variable the hosts draw with,
  `--app-<token>`: the top bar, the logo, page and card surfaces, text, lines, the five chart colors (`subject-1` to
  `subject-5`), and the cards' corners and shadows. `THEME_TOKENS` in `@armature/core` names them all.
- **Status colors are not a theme's.** A Statistic's *Success*, *Warning*, *Danger*, and *Info* use
  `--app-status-*`, and errors use `--app-error`; `web/hosts/look.css` sets them once for light and once for dark.
- **The hosts** put the chosen theme's values on `<body>` (`ThemeService`, with core's `themeStyle`), keep
  `dark-theme` in step with its mode, and build MUI's theme from it; Angular Material's primary color tokens point at
  `--app-brand`. Charts read the variables and draw again when `data-theme` changes.
- **The backend** reads the ids from its copy of the catalog to refuse a theme no host can draw
  (`PUT /appearance/me`).

## Steps

1. **Add the theme** to `contracts/themes/themes.json`: an `id` (lower case words joined by hyphens), a
   `displayName`, a one line `description` for the Appearance dialog, a `mode`, and every token. Start from the theme
   closest to yours.
2. **Copy the file** to `web/packages/core/src/theme/theme-catalog.ts` (the same array) and to
   `backend/src/main/resources/themes/themes.json`. Tests in both places fail until the three agree.
3. **Run core's tests:** `cd web/packages/core && npm run build && npm test`. `themes.test.ts` checks that text and
   secondary text reach 4.5 to 1 on the page and on cards, top bar text on the top bar, text on a brand button, brand
   text on a brand tint, and that neighboring chart colors are at least 8 apart (OKLab, times 100) for people with
   protan, deutan, or tritan vision. Reorder the chart colors before you change them: order alone often passes.
4. **Update the backend's list** in `ThemeCatalogTest` and `AppearanceApiTest`, and the conformance scenario
   `web/conformance/tests/theme.spec.ts`, which counts the themes.
5. **Describe it** in the user guide's *Choose a theme* table.

## Result

The theme appears in every host's Appearance dialog and can be saved for a person, with no change to any component.
