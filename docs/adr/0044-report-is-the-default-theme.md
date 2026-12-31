# 44. Report is the default theme

## Status

Accepted (SPEC-INC-21, 21e, chosen by the owner on 2026-12-31).

## Context and Problem Statement

Armature looked like an engineering tool to someone who saw an earlier version. INC-21 built a Report theme (paper,
serif headlines, gadgets as open sections under a rule) as one choice in Appearance, beside Armature dark, the default
since INC-17. Which theme should someone who has not chosen see?

## Considered Options

1. Keep Armature dark the default, with Report one choice among six.
2. Make Report the default for anyone who has not chosen, keeping every choice already made.

## Decision Outcome

Option 2, as the owner chose. Report is first in `contracts/themes/themes.json` and its copies, which the backend and
the contract call "the default first", and it is core's `DEFAULT_THEME_ID`, what `ThemeRegistry.themeOf` gives anyone
who has not chosen. A saved theme stands, and so does a browser that set dark or light mode before themes.

### Consequences

- Someone who never chose a theme, signed in or not, sees Report from now on.
- Report keeps each gadget's move handle (its icon) in view, flush with the rule: as the default it must leave every
  gadget movable from the keyboard, which a handle hidden until the pointer comes does not.
- The guide's and READMEs' pictures stay in Armature dark, as since INC-17d, so they no longer show the first look;
  *Choose a theme* says so. `look.css`, the first paint before the app starts, stays Armature light and dark.
