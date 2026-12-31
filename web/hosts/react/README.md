# Armature: React host

[![Read the guides](https://img.shields.io/badge/Read_the_guides-jayhamilton.github.io%2Farmature-1f6feb?style=for-the-badge&logo=readthedocs&logoColor=white)](https://jayhamilton.github.io/armature/)

**[User guide](https://jayhamilton.github.io/armature/)** &nbsp;&middot;&nbsp; **[Developer guide](https://jayhamilton.github.io/armature/developer/)** &nbsp;&middot;&nbsp; **[API reference](https://jayhamilton.github.io/armature/developer/api/reference)**

Armature's reference web host, built with React, MUI, and Vite. It is a thin app shell: the behavior is in
[`@armature/core`](../../packages/core/README.md) and the gadgets are in
[`@armature/elements`](../../packages/elements/README.md), both shared with the [Angular host](../angular/README.md).

![A board in the React host](documentation/dashboard-overview.jpg)

What you can do on a board is beside its title (add a gadget, change the layout, publish, and a menu with the rest).
What concerns the whole app is in the top bar. Each row has its own columns, which line up with
those of the other rows, and the board's width applies to all of them:

![The Board Layouts panel](documentation/board-layouts-panel.jpg)

The [user guide](../../../docs/help/README.md) explains each function.

## Run it

Build the shared packages once, then install and start the host:

```bash
(cd ../../packages/core && npm ci && npm run build)
(cd ../../packages/elements && npm ci && npm run build)
npm ci
npm run dev
```

It opens on `http://localhost:4200`. No backend is needed: boards are kept in this browser. With the
[backend](../../../backend/README.md) running on port 8080, select **Sign in to sync** to sync them, and the assistant
can answer.

| Setting | What it does | Default |
| --- | --- | --- |
| `ARMATURE_BACKEND_URL` | The backend the dev server and `vite preview` pass requests to | `http://localhost:8080` |
| `VITE_HELP_URL` | Where the top bar's **Help** opens | `https://jayhamilton.github.io/armature/` (the published [guides site](../../../docs/site/README.md)) |

After changing `core` or `elements`, run `npm run core:refresh`, then start again with `npm run dev -- --force`. The
host installs its own copy of both, and Vite keeps another.

## Build and check

| Command | What it does |
| --- | --- |
| `npm run build` | Checks the types and builds into `dist/` |
| `npm run lint` | Runs Oxlint |

The [conformance suite](../../conformance/README.md) runs the same scenarios against this host and the Angular one.

## Where things are

| Folder in `src/app/` | What it holds |
| --- | --- |
| `menu`, `board-banner`, `sidenav` | The top bar, the board's bar, and the list of boards |
| `board`, `layout`, `library` | The board on screen, its layout panel, and the gadget library |
| `gadgets` | The registry and the card around each gadget element |
| `config-panel`, `dynamic-form`, `help-panel` | A gadget's configuration form and help |
| `agent` | The assistant panel and its cards |
| `configuration` | Settings: application, boards, endpoints, datasets, capabilities, and each tab's help |
| `theme` | The Appearance dialog and the theme in use |
| `mcp-apps` | The one MCP client that loads MCP Apps from the backend |

[`PORTING_STATUS.md`](PORTING_STATUS.md) records how this host was ported from the Angular one.
