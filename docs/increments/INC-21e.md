# INC-21e: Report is the default theme

Spec: [`.work/specs/SPEC-INC-21.md`](../../.work/specs/SPEC-INC-21.md). Branch: `inc/21e-report-default`.

## 1. Goal and vision link

**One place to see and act** (SPEC-INC-21): the first look is the report style one, as the owner chose on Dec 31 2026.

## 2. What was built

- Report is first in the theme catalog (`contracts/themes/themes.json`, the backend's copy, core's copy) and core's
  `DEFAULT_THEME_ID` is `report`, so both hosts show it to anyone who has not chosen. Armature dark's description no
  longer calls it the default.
- Report keeps each gadget's move handle in view, flush with the rule, rather than hiding it until the pointer comes:
  a hidden handle cannot take the keyboard's focus, so gadgets could not be moved from the keyboard.
- Two conformance tests about cards (transparent background, Report's own) first choose a theme with cards.
- Docs: *Choose a theme* (Report first and the default; who keeps another), *Armature at a glance*, the README and the
  Angular README. ADR 0044.

## 3. Diagrams changed

None.

## 4. Decisions

ADR 0044. The pictures stay in Armature dark.

## 5. Evidence

- `themes.test.ts`: the catalog starts with the default, Report.
- `ThemeCatalogTest`, `AppearanceApiTest`: the backend lists Report first.
- Conformance `theme.spec.ts`: someone who never chose sees Report, checked in Appearance.

## 6. Not done and why

- The guide's pictures were not taken again in Report; the owner can ask for that.

## 7. Next entry criteria

21e merged with every check green.
