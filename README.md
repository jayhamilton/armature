# Armature: A dynamic genai dashboard framework

[![Read the guides](https://img.shields.io/badge/Read_the_guides-jayhamilton.github.io%2Farmature-1f6feb?style=for-the-badge&logo=readthedocs&logoColor=white)](https://jayhamilton.github.io/armature/)

**[User guide](https://jayhamilton.github.io/armature/)** &nbsp;&middot;&nbsp; **[Developer guide](https://jayhamilton.github.io/armature/developer/)** &nbsp;&middot;&nbsp; **[API reference](https://jayhamilton.github.io/armature/developer/api/reference)**

<a href="https://jayhamilton.github.io/armature/">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/readme/landing-dark.gif">
    <img src="docs/readme/landing-light.gif" width="100%" alt="The user guide's landing animation: a store owner, a developer, and a volunteer coordinator each ask the assistant a question, and one board rebuilds itself with the gadgets that answer it.">
  </picture>
</a>

**Ask a question. Get back a live interface that answers it.**

Companies ship a separate user experience for every capability they sell. A photographer moves
between Lightroom and Photoshop; an online store checks its bill in one portal, manages
its servers in another, and watches its traffic in a third. Each product makes sense to the team that
built it, but the customer carries the cost: more logins, more layouts, and the work of joining
the answers themselves. Cognitive load grows with every portal.

Armature turns that around. **Services describe what they offer; the interface is composed on
demand, for the task in front of you.** A person or an agent asks a question, and Armature
assembles a board from the services that can answer it. That board can be refined, pinned, and
reopened later, still live.

Portals are built. Armature boards are composed.

## AI native, not AI added

Agents are first class users of the same system people use, not an assistant bolted onto screens
designed for clicking.

- **Boards are data.** Gadgets are described by schemas, so an agent can build any board a person
  can.
- **The API says what is possible now.** State gated hypermedia links drive both the buttons a
  person sees and the actions an agent takes, so agents follow links instead of needing a tool per
  action.
- **Every client reaches the same boards.** The UI, MCP clients, A2A peers, and channels such as
  Teams share the same resources and permissions; an agent acts as its user, never with more
  access.
- **One manifest extends the UI and the agent.** A service joins with a manifest, modeled on VS
  Code extensions, that contributes gadgets, data sources, commands, and agent tools together.
- **Answers become interfaces.** The assistant answers with a gadget that can be pinned and stays
  bound to its query.

## Where it stands

Every increment planned so far is built (INC-00 to INC-20). [`ROADMAP.md`](ROADMAP.md) shows each one at a glance, with
what you can do now and what is not built yet.

**Working today:**

- **Boards** in two hosts with the same functions, React (the reference) and Angular: 11 built in gadgets on one grid of
  twelve columns, moved by dragging or with the keyboard, offline work, and sync between devices.
- **Sign in, roles, and sharing**, with a board lifecycle (draft, published, locked, archived) offered through links, and
  **Share** in each board's menu.
- **An assistant** that proposes whole boards to apply or undo, answers with live gadgets you can pin, writes in the
  gadgets on a board, answers questions about Armature from the guides with their sections, and says which capabilities
  are installed. It runs on Ollama or Anthropic, and can fall back from one to the other.
- **Capabilities**: a service joins with a manifest, as an MCP server, or as an A2A agent, and brings its gadgets, data,
  commands, help, and skills. Seven are included for the demo: an online store's four services, a status map, another
  team's support engineers, and a volunteer coordinator's food drive.
- **Your own data**: connect a REST service in Settings as an endpoint, and shape what it answers into datasets for
  gadgets.
- **Your own look**: six themes, with Report (paper and serif headlines) the default, saved with you, and a transparent background for any gadget.
- **Other agents and channels**: an MCP server whose charts show in Claude Desktop, an A2A agent, and board digests by
  channel (kept in an outbox until a channel account is connected).

[`docs/increments/`](docs/increments/) reports what each increment built and left out.
[The side by side demo](docs/demo/README.md) measures Armature against four separate portals.

See [`docs/README.md`](docs/README.md) for the documentation index and
[`docs/plan/armature-plan.md`](docs/plan/armature-plan.md) for the full architecture.

[![Armature at a glance: people, agents, and other systems reach the server, which holds boards, the assistant, data sources, and capabilities](docs/architecture/c4/overview.svg)](docs/architecture/c4/overview.svg)

More pictures: [C4 views](docs/architecture/c4/README.md), [sequences](docs/architecture/sequences/README.md),
[states](docs/architecture/state/README.md), and [backend modules](docs/architecture/modules/README.md).

## Repository layout

```text
armature/
  backend/          armature-ms (Maven, Spring Boot)
  web/
    packages/       core, elements (framework free, shared by every host)
    hosts/          react (the reference), angular, portals (for the demo)
    conformance/    one Playwright suite, run against every host
  contracts/        capability manifest, event, and OpenAPI descriptions
  capabilities/     the demo's capabilities, one manifest each
  docs/             plan, principles, ADRs, increment reports, architecture (C4), user and developer guides
  .work/specs/      per-increment specs
```

## Running everything

One script builds and starts the backend and the React host. You need a Java 25 JDK and Node 24, and ports 8080 and 4200
free. Start in the `armature` folder.

**Mac** (and Linux), in Terminal:

```bash
./start.sh
```

**Windows**, in Command Prompt or PowerShell:

```bat
.\start.cmd
```

The first run takes longer, because it downloads what the build needs. When you see `Armature is running`, open
`http://localhost:4200`. To sync boards, select **Sign in to sync** and use `alice@example.com` with the password
`armature-demo`.

**To stop both,** press Ctrl+C in the same window. If Windows then asks `Terminate batch job (Y/N)?`, both have already
stopped: answer `Y`.

| If you see | Do this |
| --- | --- |
| `no JDK 25 or later found` | Install a Java 25 JDK. If it is in an unusual folder, set `JAVA_HOME` to that folder. |
| `port 8080 is already in use` (or 4200) | Stop the program that uses it. The message gives the command that finds it. |
| `Ollama is not running` | Nothing, unless you want the assistant: everything else works. For the assistant, start Ollama and run the script again. |
| `stopped while starting` | Read the logs in `.cache/logs/` (on Windows, errors are in the `.err.log` files). |

The backend keeps boards in memory, so its copy is empty after a restart. To run one part by itself, see below.

## Running each stack

### Backend (`backend/`)

From the `armature` folder:

```bash
cd backend
./mvnw spring-boot:run
```

On Windows, run `mvnw.cmd spring-boot:run` in Command Prompt or `.\mvnw.cmd spring-boot:run` in PowerShell instead of
the second line.

Runs on `http://localhost:8080`. Defaults to a local Ollama model with no API key required; see
[`backend/README.md`](backend/README.md) for model provider options, API docs (Swagger UI at
`/swagger-ui.html`), and the MCP/AG-UI/A2A protocol surface.

No model on your machine? At startup the backend tries to download the Ollama model, and it stops if it can't reach
Ollama. Set `SPRING_AI_OLLAMA_INIT_PULL_MODEL_STRATEGY` to `never` in the same terminal before you start it.
Everything works except the assistant, which gives an error only when you ask it something.

| Shell | Set it with |
| --- | --- |
| Command Prompt | `set SPRING_AI_OLLAMA_INIT_PULL_MODEL_STRATEGY=never` |
| PowerShell | `$env:SPRING_AI_OLLAMA_INIT_PULL_MODEL_STRATEGY="never"` |
| bash | `export SPRING_AI_OLLAMA_INIT_PULL_MODEL_STRATEGY=never` |

Tests, from the `backend` folder: `./mvnw -q test`, or `mvnw.cmd -q test` on Windows.

### Shared web packages (`web/packages/`)

Both hosts install these, so build them first. Start in the `armature` folder. These commands work as typed in
Command Prompt, PowerShell, and bash.

```bash
cd web/packages/core
npm ci
npm run build
cd ../../..
cd web/packages/elements
npm ci
npm run build
cd ../../..
```

The two `cd ../../..` lines take you back to the `armature` folder.

### React host (`web/hosts/react/`)

```bash
cd web/hosts/react
npm ci
npm run dev
```

Runs on `http://localhost:4200`. Boards are kept in the browser, so the backend is optional; with it, they sync once
you sign in, and the assistant can answer. More in [`web/hosts/react/README.md`](web/hosts/react/README.md).

Build: `npm run build`

### Angular host (`web/hosts/angular/`)

```bash
cd web/hosts/angular
npm ci
npm start
```

Runs on `http://localhost:4300`, with the same functions. More in
[`web/hosts/angular/README.md`](web/hosts/angular/README.md).

Build: `npx ng build` &nbsp;&middot;&nbsp; Tests: `npx ng test --watch=false --browsers=ChromeHeadless`

### Guides (`docs/site/`)

The user and developer guides, published from `main` at <https://jayhamilton.github.io/armature/>, where the hosts' **Help**
opens. See [`docs/site/README.md`](docs/site/README.md) to work on them.

### Diagrams (`docs/architecture/`)

```bash
docs/architecture/render.sh      # draw every docs/**/*.puml as SVG (needs Node)
docs/architecture/check-svg.sh   # fail if a committed SVG is stale or shown on no page (what CI runs)
```

CI runs one workflow per stack (`.github/workflows/`), each only when that stack's files change.

## History

This repository was scaffolded in INC-00a by copying the working trees of three existing
repositories, without their git history. Their commit history lives on in the originals:

- [armature-ms](https://github.com/jayhamilton/armature-ms) &rarr; `backend/`
- [armature-ui](https://github.com/jayhamilton/armature-ui) &rarr; `web/hosts/angular/`
- [armature-ui-react](https://github.com/jayhamilton/armature-ui-react) &rarr; `web/hosts/react/`

See [`docs/adr/0002-monorepo-fresh-history.md`](docs/adr/0002-monorepo-fresh-history.md) for why.
