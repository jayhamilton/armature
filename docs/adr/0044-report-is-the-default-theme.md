# ADR 0044: Report is the default theme

Status: accepted (Dec 31 2026)

## Context

Armature looked like an engineering tool to someone who saw an earlier version. INC-21 built a Report theme (paper,
serif headlines, gadgets as open sections under a rule) as one choice in Appearance, beside Armature dark, the default
since INC-17. The owner then chose to make Report the default.

## Decision

Report is the default: it is first in `contracts/themes/themes.json` (and its copies), which the backend and the
contract call "the default first", and it is core's `DEFAULT_THEME_ID`, what `ThemeRegistry.themeOf` gives anyone who
has not chosen. Choices already made stand: a saved theme, and a browser that set dark or light mode before themes.

The guide's and READMEs' pictures stay in Armature dark, as they have been taken since INC-17d; `look.css`, the first
paint before the app starts, stays Armature light and dark.

## Consequences

- Someone who never chose a theme, signed in or not, sees Report from now on.
- Report hides a gadget's move handle until the pointer or keyboard is on the gadget, so a first look is calmer and a
  move is found on the gadget.
- The pictures no longer show what a new person sees first; *Choose a theme* says so.
