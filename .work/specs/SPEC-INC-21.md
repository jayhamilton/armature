# SPEC-INC-21: Boards that read like a report

Status: **asked for by the owner on 2026-12-31.** Someone told him that an earlier app like Armature looked too much like an
engineering tool. He asked for a review of the look. A first round of quieter changes, pictured before and after, was good
but "subtle changes that may not move the needle"; he pointed to the New York Times graphics section and to illustration.
A second round was pictured (a report style board, charts that state their finding, illustrations), and he picked all four:
report style boards, charts that state the finding, illustrations, and the first round's changes.

## Goal and vision outcome

**One place to see and act.** A board is where a person reads what is going on. It should read like a report written for
them, not like the output of a data tool: headings in words, findings stated, the eye taken to what matters.

## Parts

- **21a Data that reads like a report** (`@armature/elements`, so both hosts): table headings from field names
  (`unitPrice` as Unit price), columns of states as small colored labels, days as Dec 1, long bar names on two lines
  instead of turned. Charts state their finding: a bar chart names its leader and its share of the total and draws the
  leader in the gadget's color and the rest quiet; a single line names its high point against a typical one and marks it.
  The new chart setting **Say what the chart shows** (`chartFinding`, on). With **Show Data Labels**, a bar chart drops
  the scale at its side.
- **21b Calmer screens** (both hosts): a top bar in the page's color with Settings and Help as icons, the subtitle on the
  sign in page and the browser tab but not the bar, and Synced as its icon alone; no type subtitles ("Vertical bar chart")
  on cards; one plain line on what each built in gadget is for in Add gadget, without tags or a count; the assistant opens
  with a welcome, an illustration, and three questions to try; the gadget settings in everyday words.
- **21c The Report theme** (both hosts): a sixth theme, *Report*: a paper colored page, serif
  headlines, gadgets as open sections under a rule, the board's heading with the day above it and its description as a
  lead line.
- **21d A picture beside each board's heading** (backend, core, both hosts): a board detail `illustration`, one of the
  built in illustrations or `none`; until someone chooses, one is picked for the board by its address on the server.

## Out of scope

- Findings for pie, bubble, and number charts, and findings worded by a model.
- Making *Report* the default theme: the owner chose it on Dec 31 2026 ("Make it the default"); built in **21e**:
  Report first in the catalog and `DEFAULT_THEME_ID`, so whoever has not chosen sees it. The guide's and READMEs'
  pictures are taken again in Report (**21f**, the owner's "Retake them in Report").
- New illustrations beyond the twelve built in.

## Decisions taken

1. **Findings are worked out from the numbers, not asked of a model** (ADR-0043): they are there with no model, the same
   every time, and never claim what the numbers do not show. Shares are put in words only where the words are true
   (more than half, half, nearly half, about a third); otherwise the percentage alone.
2. **A typical point is the median,** so one spike does not raise what counts as typical. A high point is compared with it
   only when it is at least twice as high.
3. **Say what the chart shows is on for every bar, line, and area chart,** a chart kept from before included; core's
   `withCardSettings` gives such a chart the checkbox when its configuration opens, so it can be turned off.
4. **A column is drawn as states** when it is called state, status, or health, or holds at most three different single
   lower case words. Names people typed (Web, Database) start with a capital and are left alone.
5. **The serif is loaded as Geist is,** from Google Fonts in the hosts' pages, so no package is added.

## Files and modules touched

`web/packages/elements` (table, chart config, chart element, value labels, table words), `web/packages/core`
(card settings), both hosts' libraries, menus, gadget headers, libraries, assistant panels, dynamic forms, board banners,
`contracts/themes/themes.json`, `web/hosts/look.css`; the gadget help pages, *Choose a theme*, ADR-0043.

## Tests

Elements: headings and states (`table-words.test.ts`); days, wrapped names, the leader, the scale with values, and both
findings (`chart-config.test.ts`). Core: older charts get the setting, pies do not, the libraries match
(`card-settings.test.ts`). Hosts: builds and the existing conformance suite; the Doc pictures workflow retakes the
pictures.

## Docs to update

Gadget help pages (bar, line, area, table), the user guide's theme page, README pictures, ADR-0043.
