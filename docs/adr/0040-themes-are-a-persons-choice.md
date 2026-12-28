# 40. Themes are a person's choice, drawn through CSS variables

## Status

Accepted. The owner chose whole-app themes on 2026-12-28, after mockups of board palettes and of themes
([SPEC-INC-17](../../.work/specs/SPEC-INC-17.md)).

## Context and Problem Statement

Armature had one look in two modes, light and dark, switched per browser. The owner first asked for color palettes as a
board option, then, after reviewing the ngx-admin themes and mockups of both, for themes that change the whole app: the
top bar, logo, cards, panels, and chart colors together. Where should the choice live, and how should the hosts draw it?

## Considered Options

- **A theme per person, for the whole app,** saved with them
- **A theme per board:** the top bar changes color as you move between board tabs, and one board looks different from
  the boards beside it
- **A palette per board, gadgets only:** the first plan; the frame keeps one look, but the owner wanted the whole app to
  change
- **Themes compiled into each host's stylesheet:** one build step per theme, and nothing a capability or the backend
  could ever add

## Decision Outcome

**A theme per person,** chosen in an Appearance dialog in place of the dark mode switch, and saved with the person
(`/appearance/me`) so it follows them across devices.

- **One catalog,** `contracts/themes/themes.json`, read by core and the backend; tests keep the copies equal.
- **A theme is CSS variables:** the hosts set the theme's `--app-*` values on `<body>` at runtime. Components already drew
  with those variables, so no component changed; MUI is given the values, and Angular Material's primary tokens point at
  them.
- **Meaning is not themed:** status colors and errors keep one value per mode, so green means the same everywhere.
- **Readable by test:** every theme must pass text contrast and color vision checks before it ships.

## Consequences

- A new theme is one entry in the catalog, checked by a test, with no code.
- Two people can see one board in different themes; a board carries no colors of its own.
- Capabilities cannot bring themes yet; the catalog and checks make that a small later step.
- An organization default for people who have chosen nothing is not built.
