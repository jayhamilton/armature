# C4 views

These views show who reaches Armature and through which doors, which is how the plan's claim of
one set of boards delivered anywhere is checked against what actually runs.

Select a picture to open it at full size. Dashed boxes and lines are options nobody has built yet.

## At a glance

Start here: who uses Armature, what the server does, and what it reaches. The views below add the detail.

[![Armature at a glance: people, agents, and other systems reach the server, which holds boards, the assistant, data sources, and capabilities](overview.svg)](overview.svg)

Source: [`overview.puml`](overview.puml).

## Ways to extend

The two ways to extend Armature without changing its code: a capability (its plugin) and the skills a trusted capability
gives the assistant. The [developer guide](https://jayhamilton.github.io/armature/developer/extend/ways-to-extend) says
when to use each.

[![Ways to extend Armature: a capability manifest adds data views, gadget types, commands, help pages, and skills](extension.svg)](extension.svg)

Source: [`extension.puml`](extension.puml).

## AI options

Where Copilot, Codex, and the model providers fit: solid lines work today, dashed ones are not built. The
[developer guide](https://jayhamilton.github.io/armature/developer/extend/copilot-and-codex) says what each needs.

[![AI options: Copilot, Codex, and the models](ai-options.svg)](ai-options.svg)

Source: [`ai-options.puml`](ai-options.puml).

## Context (current)

Armature today, its users, and the model providers, clients, agents, services, subscribers, and channels it talks to.

[![Context (current) view](context.svg)](context.svg)

Source: [`context.puml`](context.puml).

## Container (current)

The deployables as built after INC-10: `armature-ms` and its facades, the React and Angular hosts over IndexedDB, PostgreSQL with row level security, and everything they talk to. The traditional portals used in the side by side demo are not part of Armature, so they are not shown; the [demo guide](../../demo/README.md) covers them.

[![Container (current) view](container-current.svg)](container-current.svg)

Source: [`container-current.puml`](container-current.puml).

## Container (target)

The plan's target: four facades over one domain layer, a capability registry, PostgreSQL.

[![Container (target) view](container-target.svg)](container-target.svg)

Source: [`container-target.puml`](container-target.puml).

## Answers (INC-05)

How the assistant answers from a data view, and how an answer is pinned to a board and kept current: the tool, the data view catalog, answers, pinned answers, their lifecycle, and the refresher.

### From a question to an answer

How the assistant answers from a data view, and keeps the answer.

[![Answers: from a question to an answer](answers-ask.svg)](answers-ask.svg)

Source: [`answers-ask.puml`](answers-ask.puml), a view of [`answers.puml`](answers.puml).

### Pinned, and kept current

How an answer becomes a gadget on a board, and what refreshes it.

[![Answers: pinned, and kept current](answers-pin.svg)](answers-pin.svg)

Source: [`answers-pin.puml`](answers-pin.puml), a view of [`answers.puml`](answers.puml).

<details>
<summary>Answers, all in one picture</summary>

[![Answers (INC-05) view](answers.svg)](answers.svg)

</details>

Source: [`answers.puml`](answers.puml).

## Capabilities (INC-06)

How a capability's manifest is checked and kept, how it activates, and how its gadget types, data views, help, and endpoints reach the modules that use them through ports those modules own.

### Registering and activating

How a manifest is checked and kept, and what must answer before a capability is active.

[![Capabilities: registering and activating](capabilities-register.svg)](capabilities-register.svg)

Source: [`capabilities-register.puml`](capabilities-register.puml), a view of [`capabilities.puml`](capabilities.puml).

### What a live one adds

How gadget types, data views, help pages, and endpoints reach the modules that use them, and what wakes a capability.

[![Capabilities: what a live one adds](capabilities-contributions.svg)](capabilities-contributions.svg)

Source: [`capabilities-contributions.puml`](capabilities-contributions.puml), a view of [`capabilities.puml`](capabilities.puml).

### Using its tools, apps, and agents

How the assistant and the gadgets reach a capability's MCP server or A2A agent.

[![Capabilities: using its tools, apps, and agents](capabilities-tools.svg)](capabilities-tools.svg)

Source: [`capabilities-tools.puml`](capabilities-tools.puml), a view of [`capabilities.puml`](capabilities.puml).

<details>
<summary>Capabilities, all in one picture</summary>

[![Capabilities (INC-06) view](capabilities.svg)](capabilities.svg)

</details>

Source: [`capabilities.puml`](capabilities.puml).

## Data sources (INC-04)

How a gadget gets its data: the element, core's data and stream clients, the data source strategies and registry, the demo services, and the event stream.

### How a gadget gets its data

From the gadget to the service and back, and how a change at the service reaches an open board.

[![Data sources: how a gadget gets its data](data-sources-read.svg)](data-sources-read.svg)

Source: [`data-sources-read.puml`](data-sources-read.puml), a view of [`data-sources.puml`](data-sources.puml).

### Bringing your own service

Defining an endpoint, approving its host, and making a dataset from what it answers.

[![Data sources: bringing your own service](data-sources-define.svg)](data-sources-define.svg)

Source: [`data-sources-define.puml`](data-sources-define.puml), a view of [`data-sources.puml`](data-sources.puml).

<details>
<summary>Data sources, all in one picture</summary>

[![Data sources (INC-04) view](data-sources.svg)](data-sources.svg)

</details>

Source: [`data-sources.puml`](data-sources.puml).

## Web layers (target)

Five hosts over `@armature/elements` and `@armature/core`; the React and Angular hosts exist, the Svelte, Lit, and vanilla hosts are not built.

[![Web layers (target) view](web-layers-target.svg)](web-layers-target.svg)

Source: [`web-layers-target.puml`](web-layers-target.puml).

## About these views

Every element in a *current* view maps to a real directory or deployable; the set was checked against the code at the end of the plan (INC-10f). The *target* view is the
plan's destination; as each increment builds part of it, that increment updates the current view.
Backend module and component views are generated by Spring Modulith in [`../modules/`](../modules/README.md).

To change a diagram, edit the `.puml`, run `docs/architecture/render.sh`, and commit both files.
A view names a larger diagram (`!include`) and the boxes it shows (`restore`); the lines between them come along.
CI runs `docs/architecture/check-svg.sh`, which fails if they disagree
([ADR-0013](../../adr/0013-diagrams-as-code.md)).
