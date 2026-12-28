# INC-17d: Themes in the guides

Spec: [`.work/specs/SPEC-INC-17.md`](../../.work/specs/SPEC-INC-17.md). Branch: `inc/17d-theme-docs`.

## 1. Goal and vision link

Themes (17a to 17c) are only useful if people find them. This part writes them into the user guide, the developer
guide, and the decision record, and takes the pictures again.

## 2. What was built

- **User guide:** a new task page, *Choose a theme*, under *Get started*, with a picture of the Appearance dialog over
  a board in Cosmic, the five themes in a table, and what stays the same (what colors mean, your boards, readability).
  *Armature at a glance* lists themes, and the Statistic's page says its Success, Warning, and Danger colors keep their
  meaning in every theme.
- **Developer guide:** *Add a theme*, under *Extend*: where the colors come from, the catalog's three copies, and the
  readability checks.
- **ADR-0040:** themes are a person's choice, drawn through CSS variables.
- **The Angular README** describes Appearance in place of the dark mode switch; its picture shows the dialog.
- **Pictures:** `choose-a-theme.png` is new, taken by the guide's capture script; the README's account picture was
  taken again. The other pictures stay in Armature dark.

## 3. Diagrams changed

None.

## 4. Decisions

- **The page sits under *Get started*,** next to signing in: choosing how the app looks is one of the first things a
  person does, and it is not about any one board.
- **The pictures stay in Armature dark,** the default, so they match what a new person sees.

## 5. Evidence

- The user guide builds, with the new page in its sidebar.
- The pictures come from the Doc pictures workflow on this branch.

## 6. Not done and why

- Capability themes and an organization default: not in this plan (SPEC-INC-17, questions 4 and 6).

## 7. Next part's entry criteria

None: SPEC-INC-17 is complete.
