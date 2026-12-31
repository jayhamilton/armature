<img src="documentation/logo.png" alt="Armature logo" width="96">

# Armature: A dynamic genai dashboard framework

[![Read the guides](https://img.shields.io/badge/Read_the_guides-jayhamilton.github.io%2Farmature-1f6feb?style=for-the-badge&logo=readthedocs&logoColor=white)](https://jayhamilton.github.io/armature/)

**[User guide](https://jayhamilton.github.io/armature/)** &nbsp;&middot;&nbsp; **[Developer guide](https://jayhamilton.github.io/armature/developer/)** &nbsp;&middot;&nbsp; **[API reference](https://jayhamilton.github.io/armature/developer/api/reference)**

**A runtime for interfaces that are described rather than built.**

Gadgets, their configuration forms, and board layouts are all defined as data and composed at runtime, so adding a new gadget means adding a component and a JSON entry rather than rewriting the dashboard.

An armature is the internal skeleton a sculptor builds around, shaped to hold a form nobody has committed to yet. That is the idea here. The framework holds the structure and makes no assumptions about what gets attached to it, or when, or by whom. Increasingly that "whom" includes an AI agent composing an interface on request, which works for the same reason a person configuring a board works: every board, gadget, and configuration form is JSON rather than code.

This is Armature's Angular and Angular Material host. The strategy does not depend on either: the [React host](../react/README.md) offers the same functions from the same shared packages. See the following [blog post](https://jaystevenhamilton.medium.com/one-conversation-instead-of-twelve-portals-fb756573207b?postPublishedType=repub).

![Dashboard overview](documentation/dashboard-overview.jpg)

## Quick Start

A fresh install has no boards yet. The empty state walks through both steps needed to get a dashboard on screen — open **Settings** to create a board, then select **Add gadget** beside its title to populate it.

![Quick start walkthrough](documentation/quick-start.gif)

## Design Principles

### The framework makes no assumptions about gadgets

Boards are defined and configured at **runtime**, from JSON, rather than being laid out at build time. Because of that, the framework does not assume which gadgets a board will contain, or even which gadgets will eventually exist. A gadget nobody has envisioned yet can be introduced by adding its component and a library entry; the board, layout, drag-and-drop, and configuration machinery need no changes to accommodate it.

The practical consequence is that the person *using* the dashboard decides what it presents, not the person who built it. Which gadgets appear, how many, on which boards, arranged in which layout, showing what data. All of it is a runtime decision.

### Gadgets are templates; boards hold instances

A gadget in the library is a template. What lands on a board is an **instance**. You can place many instances of the same gadget across one board or several, and each instance carries its own configuration and its own data — two Bar Charts side by side can show entirely unrelated series.

Each instance is identified by a generated `instanceId` and stores its own copy of the gadget's property pages, which is why configuring one never affects another. It also means an instance is a snapshot: a gadget already on a board keeps the property definitions it was created with, so changes to `library.json` apply to newly added instances rather than retroactively to existing ones.

### Data is configured, not wired

A gadget's data comes from a **data source** chosen in its configuration panel, never from code written for that gadget. It can be JSON typed into the panel's editor, which needs no backend, or a dataset, made in Settings from what a REST service answers, which the backend reads (see [Connect a gadget to data](../../../docs/help/tasks/connect-a-gadget-to-data.md)). A registered capability adds gadgets that arrive with their data source already set.

### Local-first, with an optional backend

Boards are kept in the browser, in IndexedDB, and a change is applied there at once. With no backend the dashboard still runs, on that device only. Signed in to the [backend](../../../backend/README.md), the same boards sync in the background, work offline, and follow you to another device; a change made in two places is shown as a conflict to resolve, never overwritten silently. See [Web hosts and sync](../../../docs/developer/architecture/web-hosts-and-sync.md).

### Toward report-style boards

Most of the gadgets below are chart/data widgets, but the framework is growing toward supporting mixed text-and-visualization "story" boards — narrative commentary alongside charts, in the spirit of data-journalism graphics — rather than only dashboards of isolated widgets. The Text and Video gadgets, plus the per-gadget help system (all described below), are the first steps in that direction.

## Built With

* JSON driven — gadgets and their property pages come from a library definition
* [`@armature/core`](../../packages/core/README.md) and [`@armature/elements`](../../packages/elements/README.md) — the behavior and the gadgets every host shares
* [Angular Dynamic Components](https://angular.io/guide/dynamic-component-loader) — gadgets are instantiated at runtime via a signal-based, lazily-loaded registry
* [Angular Dynamic Forms](https://angular.io/guide/dynamic-form) — configuration forms are generated from each gadget's JSON
* [Chart.js](https://www.chartjs.org) — charts, inside the shared gadget elements
* [marked](https://marked.js.org/) — renders markdown content (Text gadget, gadget help panel) to HTML
* Angular Material 3, drawn in the theme a person chooses (Report, the default, Armature dark, Armature light, Light, Corporate, Cosmic)

## Blog Post

[Medium Blog Post](https://jaystevenhamilton.medium.com/design-of-a-dashboard-framework-c26367cfea64)

---

## Features

### Agentic Assistant

**Assistant**, in the top bar, opens a side panel. Ask it a question or ask it for a board, and it answers with text, streamed as the model writes it, and with cards:

- **Proposed board**: a new board, or changes to the one on screen, listed in plain words. Nothing changes until you select **Apply**, and **Undo** takes it back.
- **Answer**: live data shown as a gadget, which you can pin to a board to keep it current.

It acts with your permissions and no more. The panel also takes voice input and can read replies aloud, through the browser's own speech support.

The backend uses a local Ollama model unless told otherwise; see [Model provider](../../../backend/README.md#model-provider).

![Agentic assistant panel](documentation/agentic-panel.jpg)

#### App gadgets

A capability can supply a gadget it draws itself, as an [MCP App](https://modelcontextprotocol.io/extensions/apps/overview). It runs in a sandboxed iframe on the board, and may call its service's tools only as far as the capability is trusted. See [MCP App](../../../docs/help/gadgets/mcp-app.md).

### Boards

Multiple dashboards, each with its own title, description, and Material icon. The current board's identity is shown in a banner beneath the top bar, beside what you can do with it (**Add gadget**, **Layout**, its next step, and a menu with the rest), and boards are switched from the navigation rail on the left. The rail collapses to icons only when you want the space back.

![Board navigation](documentation/board-navigation.jpg)

Boards are created and edited from the configuration dialog, which also carries the description and icon shown in the banner and navigation.

![Board configuration](documentation/board-configuration.jpg)

Icons are chosen with a searchable picker drawn from the Material Icons set — no image assets involved.

![Icon picker](documentation/icon-picker.jpg)

### Rows and Layouts

A board is made of rows, and **each row has its own column layout**, so a three-across KPI strip can sit above a two-column detail row. All rows share one grid of twelve columns, so their columns line up and a gadget can span the columns of the row below it. The board's width (full, normal, or narrow) applies to every row. Rows can be added, removed, and dragged into a different order, and the column choice applies to whichever row is selected.

Removing a row relocates its gadgets into the first remaining row rather than discarding them.

![Board layouts panel](documentation/board-layouts-panel.jpg)

Available layouts: one column, two equal, one third and two thirds (either way round), three equal, and four equal. Gadgets can be dragged between columns and between rows.

### Gadget Library

**Add gadget** opens a side panel listing the built in gadgets, from the library JSON, and any that registered capabilities contribute. Each card shows a colored accent matching its gadget type and lifts off the panel background with a soft shadow rather than a hard outline.

![Gadget library](documentation/gadget-library.jpg)

The panel can also collapse to an icon-only rail — each icon still carries its gadget's color and a tooltip, and adds that gadget to the board on click. The collapsed state is persisted, so it stays out of the way once you've dismissed it.

![Gadget library, collapsed to an icon rail](documentation/gadget-library-minimal.jpg)

The Illustration gadget places a decorative [unDraw](https://undraw.co) illustration on the board — useful for empty-state framing or breaking up a page of charts and tables.

![Illustration gadget](documentation/illustration-gadget.jpg)

| Gadget | Purpose |
|---|---|
| Bar Chart | Vertical bar chart for categorical data |
| Area Chart | Multi-series area chart for trends over time |
| Line Chart | Multi-series line chart |
| Pie Chart | Proportional data |
| Bubble Chart | Three-dimensional (x / y / size) data |
| Illustration | A decorative [unDraw](https://undraw.co) illustration, picked from a curated local set, with a Small/Medium/Large size control |
| Number Card | KPI metric tiles |
| Table | Rows of tabular data with striping, density, row numbers, and column selection |
| Statistic | A single metric with an icon, color theme, and trend indicator |
| Text | A block of markdown-formatted narrative content — headings, links, lists, quotes, code, tables, images. Title/subtitle are optional, so it can read as plain continuing text |
| Video | Embeds a YouTube video from a pasted URL or bare video ID, with an optional muted-autoplay toggle |

### Gadget Configuration

Each gadget's header carries three icons — **Help**, **Configure**, and **Remove** — which appear when the gadget is pointed at or reached with the keyboard, and stay on a touch screen. Selecting **Configure** opens a side panel whose form is generated from that gadget's property definitions; the card shows a configuration-mode indicator while the panel is open, and edits are applied live.

![Gadget configuration](documentation/gadget-configuration.jpg)

Supported form controls: `textbox`, `number`, `checkbox`, `dropdown`, `dropdown-ms`, `date`, `textarea`, `upload`, `hidden`, `section`, `icon-picker`, `ace-editor`, `json-forms`, and `markdown`. Manual gadget data is edited as JSON in an embedded Ace editor; `endpoint-picker` and `illustration-picker` choose a data endpoint and an illustration.

The `markdown` control (used by the Text gadget's content field) is aimed at people who don't already know markdown syntax: a small toolbar inserts the right syntax at the cursor — bold, italic, headings, lists, quotes, inline code, links — and a live preview sits next to the raw text so the effect of each edit is immediately visible.

![Markdown editor](documentation/markdown-editor.jpg)

The markdown toolbar's **Insert illustration** button places one of the same unDraw illustrations inline with the text, at a chosen Small/Medium/Large size, instead of typing the image path by hand.

![Insert illustration picker in the markdown editor](documentation/insert-illustration.jpg)

### Gadget Help

Selecting **Help** opens a side panel with that gadget's own documentation — its purpose, its configuration options, and the JSON shape its data control expects. Help content is markdown, one file per gadget type, so it's easy to keep in sync as gadgets evolve.

![Gadget help panel](documentation/help-panel.jpg)

### Pausing Editing

**Pause editing**, in the menu beside the board's title, makes the board read-only on your screen; nothing changes on the server, and **Resume editing** takes its place beside the title. (Locking a board for everyone is a [board state](../../../docs/help/concepts/board-states.md).) While paused, gadget headers shrink to bare content — no Configure/Help/Remove icons, no title, subtitle, or icon — drag-and-drop is disabled, and **Settings**, **Add gadget**, and **Layout** hide. Useful for a shared or kiosk display where accidental edits aren't welcome.

![Board with editing paused](documentation/editing-paused.jpg)

### Application Configuration

Application-wide settings, independent of any single board:

- **Application title** — shown in the top bar, kept in this browser, with a reset back to the built-in default.
- **Application subtitle** — shown beside the title on wide screens, under it on the sign in page, and in the browser tab; can be cleared, and reset to the built-in "A dynamic genai dashboard framework".
- **Transparent card backgrounds** — a toggle that drops the card fill and shadow from every gadget on the board, so gadgets sit directly on the page background instead of inside their own card.

![Application configuration](documentation/application-configuration.jpg)

Every tab of the dialog has a help link at the end of the tab names, such as **Help with Application**. It opens that tab's help in a side panel inside the dialog, beside the tab, and follows when another tab is opened. The pages are in [`docs/help/settings`](../../../docs/help/settings), shared with the React host and the user guide.

![The Application tab with its help open beside it](documentation/settings-help.jpg)

### Themes

**Appearance**, in the **Account** menu, picks one of six themes for the entire app (the top bar, Material components, side panels, cards, and charts): Report, the default, Armature dark, Armature light, Light, Corporate, or Cosmic. Once signed in, the choice is saved with the person and follows them to every device ([SPEC-INC-17](../../../.work/specs/SPEC-INC-17.md)).

![The Appearance dialog, with Report, the default, chosen](documentation/appearance.jpg)

### Persistence

Boards, their rows, and their gadgets are kept in IndexedDB, so they survive a reload with no backend, and sync to the backend once you sign in. Preferences such as the theme and the application title and subtitle stay in `localStorage`, in this browser only.

---

## Developers Guide: Creating A Gadget

Most new gadgets need no code in this host. A capability's manifest can contribute one that reuses an existing element, and a new way of drawing data is a custom element in [`@armature/elements`](../../packages/elements/README.md), which every host renders unchanged. Follow [Add a gadget element](../../../docs/developer/extend/add-a-gadget-element.md). The parts in this host are:

- **The library entry**, in both [library.json](src/assets/api/library.json) and `library-prod.json` (which production builds read). It drives the library card and the generated configuration form; an example is below.
- **The registry**, [gadget-registry.ts](src/app/gadgets/gadget-registry.ts), which maps each `componentType` to a lazily loaded component. Elements registered in `GADGET_ELEMENTS` are picked up from there. Only Text and App gadgets have components of their own here.
- **Icons**: `icon` is a [Material Icons](https://fonts.google.com/icons?icon.set=Material+Icons) name, such as `"bar_chart"`. The icon picker's list is in [icon-options.ts](src/app/shared/icon-picker/icon-options.ts).
- **Help**: a page in `docs/help/gadgets/` at the root of the repository, copied into `src/assets/help` on install and build.

### JSON Definition

```json
[
  {
    "componentType": "StatisticComponent",
    "title": "Statistic",
    "subtitle": "Single metric",
    "description": "Add a single statistic with an icon and color theme.",
    "icon": "speed",
    "instanceId": -1,
    "tags": [],
    "propertyPages": [
      {
        "displayName": "Configuration",
        "groupId": "config",
        "position": 10,
        "properties": [
          {
            "controlType": "textbox",
            "key": "title",
            "label": "Title",
            "value": "Statistic",
            "required": true,
            "order": 1
          },
          {
            "controlType": "icon-picker",
            "key": "statIcon",
            "label": "Icon",
            "value": "speed",
            "required": false,
            "order": 21
          },
          {
            "controlType": "dropdown",
            "key": "statTheme",
            "label": "Theme",
            "value": "brand",
            "required": false,
            "order": 22,
            "options": [
              { "key": "brand", "value": "Brand" },
              { "key": "success", "value": "Success (green)" }
            ]
          }
        ]
      }
    ],
    "actions": [{ "name": "add" }]
  }
]
```

---

## Development

This host uses the [Angular CLI](https://angular.dev/tools/cli). Build the shared packages once before installing it:

```bash
(cd ../../packages/core && npm ci && npm run build)
(cd ../../packages/elements && npm ci && npm run build)
npm ci
```

After changing either package, run `npm run core:refresh` here and restart the dev server.

### Development server

Run `npm start`, then open `http://localhost:4300/`. The app reloads when source files change.

The opening page's form is filled in for you and opens the boards kept in this browser. To sync, select **Sign in to sync** and sign in as one of the [demo users](../../../backend/README.md#signing-in), with the backend running.

### Build

Run `ng build` to build the project. Artifacts are written to `dist/`.

### Tests

`npx ng test --watch=false --browsers=ChromeHeadless` runs the unit tests. The [conformance suite](../../conformance/README.md) runs the same scenarios against this host and the React one.
