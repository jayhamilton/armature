# INC-21a: Data that reads like a report

Spec: [`.work/specs/SPEC-INC-21.md`](../../.work/specs/SPEC-INC-21.md). Branch: `inc/21a-report-data`.

## 1. Goal and vision link

**One place to see and act** (SPEC-INC-21): the gadgets every host draws now read like a report. Tables use words a
person would write, and charts say what they show.

## 2. What was built

- **Tables:** headings from field names (`unitPrice` and `unit_price` as Unit price, capitals such as CPU kept); a column
  of states shows each as a small label, green when well, red when not, gray otherwise (`table-words.ts`).
- **Charts:** days such as 2026-12-01 show as Dec 1; long bar names go on two lines instead of being turned.
- **Say what the chart shows** (`chartFinding`, on): a bar chart writes its leader and share above it and draws the
  leader in the gadget's color with the others quiet; a single line or area writes its high point against a typical one
  (the median) and marks it on the chart (`pointNote` plugin).
- **Show Data Labels** on a bar chart now drops the scale at the side, which only repeated the values.
- **Core:** `withCardSettings` gives a bar, line, or area chart kept from before the setting existed its checkbox, ticked,
  so it can be turned off; `setsCardSettings` counts it.
- **Libraries:** the checkbox in both hosts' `library.json` and `library-prod.json` for bar, line, and area charts.
- **Docs:** the bar, line, area, and table help pages; ADR-0043.

## 3. Diagrams changed

None.

## 4. Decisions

Spec decisions 1 to 4; ADR-0043.

## 5. Evidence

- `table-words.test.ts`: headings, which columns are states, and their colors.
- `chart-config.test.ts`: days, two line names, the leader's colors, the scale with values, both findings and their
  wording, and the note's place; the earlier tests that check one color turn the finding off.
- `card-settings.test.ts`: an older chart gets the setting under its heading and only once, a pie does not, and every
  library has it as core writes it.

## 6. Not done and why

- The hosts' screens (21b) and the Report theme with illustrations (21c) follow in their own pull requests.
- Findings for pie, bubble, and number charts.

## 7. Next entry criteria

21a merged with every check green.
