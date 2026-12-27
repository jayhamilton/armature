# Application modules

Module diagrams show that consolidation does not become a new monolith: each backend module has a
published API, declares which modules it may depend on, and is verified by a test.

## Overview

The modules that do Armature's work, and how they use each other. The shared foundations nearly every module depends
on (patterns, problem, TMF 630, lifecycle, identity), the configuration, and the demo services are left out, because
their arrows hide all the others. Select a picture to open it at full size.

[![Backend modules, without the shared foundations](components-overview.svg)](components-overview.svg)

<details>
<summary>Every module and every dependency</summary>

[![Every backend module and the dependencies between them](components.svg)](components.svg)

</details>

## Module by module

Each picture shows one module and what it reaches directly, grouped by how.

<details>
<summary>A2A agent (<code>a2a</code>)</summary>

[![The A2A agent module and what it depends on](module-a2a.svg)](module-a2a.svg)

</details>

<details>
<summary>A2A client (<code>a2aclient</code>)</summary>

[![The A2A client module and what it depends on](module-a2aclient.svg)](module-a2aclient.svg)

</details>

<details>
<summary>Agent (<code>agent</code>)</summary>

[![The Agent module and what it depends on](module-agent.svg)](module-agent.svg)

</details>

<details>
<summary>Answer (<code>answer</code>)</summary>

[![The Answer module and what it depends on](module-answer.svg)](module-answer.svg)

</details>

<details>
<summary>Audit (<code>audit</code>)</summary>

[![The Audit module and what it depends on](module-audit.svg)](module-audit.svg)

</details>

<details>
<summary>Board (<code>board</code>)</summary>

[![The Board module and what it depends on](module-board.svg)](module-board.svg)

</details>

<details>
<summary>Capability (<code>capability</code>)</summary>

[![The Capability module and what it depends on](module-capability.svg)](module-capability.svg)

</details>

<details>
<summary>Channel (<code>channel</code>)</summary>

[![The Channel module and what it depends on](module-channel.svg)](module-channel.svg)

</details>

<details>
<summary>Configuration (<code>config</code>)</summary>

[![The Configuration module and what it depends on](module-config.svg)](module-config.svg)

</details>

<details>
<summary>Data source (<code>datasource</code>)</summary>

[![The Data source module and what it depends on](module-datasource.svg)](module-datasource.svg)

</details>

<details>
<summary>Demo services (<code>demo</code>)</summary>

[![The Demo services module and what it depends on](module-demo.svg)](module-demo.svg)

</details>

<details>
<summary>Help (<code>help</code>)</summary>

[![The Help module and what it depends on](module-help.svg)](module-help.svg)

</details>

<details>
<summary>Hub (<code>hub</code>)</summary>

[![The Hub module and what it depends on](module-hub.svg)](module-hub.svg)

</details>

<details>
<summary>Identity (<code>identity</code>)</summary>

[![The Identity module and what it depends on](module-identity.svg)](module-identity.svg)

</details>

<details>
<summary>Lifecycle (<code>lifecycle</code>)</summary>

[![The Lifecycle module and what it depends on](module-lifecycle.svg)](module-lifecycle.svg)

</details>

<details>
<summary>MCP Apps (<code>mcpapp</code>)</summary>

[![The MCP Apps module and what it depends on](module-mcpapp.svg)](module-mcpapp.svg)

</details>

<details>
<summary>MCP client (<code>mcpclient</code>)</summary>

[![The MCP client module and what it depends on](module-mcpclient.svg)](module-mcpclient.svg)

</details>

<details>
<summary>Model providers (<code>model</code>)</summary>

[![The Model providers module and what it depends on](module-model.svg)](module-model.svg)

</details>

<details>
<summary>Patterns (<code>patterns</code>)</summary>

[![The Patterns module and what it depends on](module-patterns.svg)](module-patterns.svg)

</details>

<details>
<summary>Problem (<code>problem</code>)</summary>

[![The Problem module and what it depends on](module-problem.svg)](module-problem.svg)

</details>

<details>
<summary>Event stream (<code>stream</code>)</summary>

[![The Event stream module and what it depends on](module-stream.svg)](module-stream.svg)

</details>

<details>
<summary>TMF 630 (<code>tmf</code>)</summary>

[![The TMF 630 module and what it depends on](module-tmf.svg)](module-tmf.svg)

</details>

## How these are made

**Generated, not drawn.** `ModuleDocumentationTest` (Spring Modulith `Documenter`) writes these
files from the same `ApplicationModules` that `ModularityTest` verifies
([ADR-0008](../../adr/0008-spring-modulith-in-process-events.md)):

| File | Contents |
| --- | --- |
| [`components-overview.svg`](components-overview.svg) | The modules that do the work, without the shared foundations |
| [`components.svg`](components.svg) | Every module, and what it needs, as a grid |
| `module-<name>.svg` | One module and what it reaches directly: uses, listens to, depends on |
| `module-<name>.adoc` | The module canvas: base package, Spring components, events, configuration |

To update after changing module structure:

```bash
cd backend && ./mvnw test -Dtest=ModuleDocumentationTest
cd .. && docs/architecture/render.sh
```

The Docs workflow fails if an SVG no longer matches its `.puml`
([ADR-0013](../../adr/0013-diagrams-as-code.md)).
