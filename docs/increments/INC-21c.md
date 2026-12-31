# INC-21c: The Report theme

Spec: [`.work/specs/SPEC-INC-21.md`](../../.work/specs/SPEC-INC-21.md). Branch: `inc/21c-report-theme` (on 21b).

## 1. Goal and vision link

**One place to see and act** (SPEC-INC-21): a board can read like a newspaper's graphics page, which the owner pointed
to as the look he wants.

## 2. What was built (both hosts)

- **A sixth theme, Report,** in the catalog (`contracts/themes/themes.json`, the backend's copy, core's copy): a paper
  colored page and top bar, black text, a quiet blue for actions, square cards whose shadow is a 2 px black rule on top,
  and five chart colors that pass the readability checks.
- **A new token, `font-headline`,** the face of headlines (a board's title, a gadget's title, a chart's sentence, the
  assistant's welcome): the app's font in every theme but Report, which uses Source Serif 4, loaded from Google Fonts as
  Geist is.
- **`web/hosts/report.css`,** what tokens cannot say, under `body[data-theme='report']`: the board's heading with the day
  above it (`banner-kicker`, new in both banners) and its description as a lead line, and gadgets as open sections with
  their words flush with the rule. A gadget shown full size keeps its usual card.
- **Docs:** *Choose a theme* lists Report with a picture; the README counts six themes.

## 3. Diagrams changed

None.

## 4. Decisions

Spec decisions 5 (the serif loads as Geist does) and: Report is a choice in Appearance, not the default; the owner is
asked whether it should be.

## 5. Evidence

- `themes.test.ts`: every theme, Report included, passes the readability checks and has every token; `look.css` still
  matches Armature light and dark, `font-headline` included.
- `ThemeCatalogTest` and `AppearanceApiTest`: six themes, Report last.
- Conformance `theme.spec.ts`: Appearance offers six themes; choosing Report shows the dateline and the serif on the
  board's and the gadget's titles.

## 6. Not done and why

- Choosing a board's illustration is 21d.

## 7. Next entry criteria

21c merged with every check green.
