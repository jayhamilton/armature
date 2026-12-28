---
name: armature-create-capability
description: Create an Armature capability (a manifest folder with its endpoint, data sources, gadget types, commands, menus with when clauses, settings, and help pages) and prove it by registering and activating it in a local Armature. Use when a team wants its service to show up in Armature without changing Armature's code.
---

# Create a capability

A capability is one JSON manifest that adds a service to Armature (ADR-0012, SPEC-INC-06). Registering it
adds its endpoint, data views, gadget types, commands, settings, and help to every host; disabling it takes
them away. The manifest is the whole change: no Java, no host code, no Armature release.

Read first: `docs/extension/README.md`, `docs/extension/manifest-reference.md` (every member), and one of the
demo folders under `capabilities/` (`hosting` has every contribution point).

## First, check you need one

- A gadget that reads an existing endpoint, chosen by a person once, is a `RestSource` set in the gadget's
  configuration. A capability is for a service many boards and the assistant should know about.
- A new way of reaching data (MCP, a queue) is a data source strategy (`armature-add-data-source`), and a new
  way of drawing is an element (`armature-add-gadget`). A capability only combines what exists.

## If the service is an MCP server

A service that already speaks MCP (streamable HTTP) needs only two lines (SPEC-INC-07):

```json
{ "id": "status-map",
  "mcpServer": "https://status.example.org/mcp" }
```

Armature reads the rest from the server when it registers: name, version, description, every tool, and a gadget
type for each tool whose `_meta.ui.resourceUri` points at an MCP App. Before you register:

- Put the server's host on `armature.datasource.allowed-hosts`. The server must answer `initialize` with no
  credential; Armature has no MCP sign in yet.
- Mark read only tools with `readOnlyHint: true`. Below `trusted`, only those reach the assistant and an app's view.
- No server yet? Copy `.claude/skills/armature-create-capability/assets/mcp-server` (one read only tool, a manifest,
  and a test) and replace its tool. `scripts/run-local.sh`, beside this skill, starts it and says how to register it.
- Decide `trust` (`untrusted` by default, then `limited`, then `trusted`) and, for an app that loads tiles or
  scripts from elsewhere, list them in the resource's `_meta.ui.csp` and the manifest's `app.origins`; a view reaches
  only origins both name (ADR-0030).
- Add `displayName`, `description`, or `tools` filters only to override what the server says.

A `mcp-server-unavailable` answer means the server could not be read: nothing is stored, so fix the address or the
allow list and register again. Then prove it as below, with the app gadget in the library and the tools in
`GET /capability/{id}/tool`. `capabilities/status-map` is the worked example.

## If the service is an A2A agent

Name the agent by its card under `contributes.agents` (`id`, `card`, and optionally `name` and `description`), then
add a data source whose source is `{ "@type": "A2aSkillSource", "agent": "<id>", "skill": "<skill id>", "input": {...},
"select": "/..." }`. Armature sends the input as a data part and reads the finished task's first data artifact. Set
`engines.armature` to `^1.2.0`. Before you register:

- Put the card's host on `armature.datasource.allowed-hosts`; the card's JSON-RPC `url` must be on the same origin
  or allowed too. The agent must answer with no credential; Armature does not sign in to peers yet.
- The skill must finish within 15 seconds and return a data artifact (or JSON text).

Activation reads the card; a card that does not answer leaves the capability `FAILED` with `data-source-unavailable`
naming the agent, and `arm:retry` tries again. `capabilities/support-engineers` is the worked example.

## If the service sends events

A service with a TMF event hub can tell Armature when its data changes, instead of Armature reading it again on a
timer (INC-09a). Declare each event under `contributes.events` with its JSON Schema, the endpoints whose data it
`affects`, and `hub.endpoint`; Armature subscribes at the hub with a signing secret when the capability is registered,
and refreshes gadgets and pinned answers over the affected data when an event arrives. The service must sign its
calls the Standard Webhooks way with that secret. Give the data sources over that data `updateMode: push`, and add
`onEvent:<type>` to `activationEvents` if the capability should wake on the event. The `armature-add-event` skill,
part B, has the details.

## Steps

1. **Make the folder** `capabilities/<id>/` with `manifest.json` and `help/`. The id is lower case words joined
   by hyphens, and it is permanent. A capability for another team's own deployment can live in their repository;
   the folder shape is the same.
2. **Write the top level**: `@type: CapabilityManifest`, `id`, `publisher`, `version` (start at `1.0.0`),
   `displayName`, `description`, `engines: { "armature": "^1.0.0" }`, and `activationEvents` (usually
   `onBoardOpen` and `onAsk:<a word people use for the service>`).
3. **Endpoint.** One entry per service address. An address outside Armature must be on
   `armature.datasource.allowed-hosts`; give `health` only if the service has a cheap path that answers 2xx.
   Never put a credential in the manifest: credentials are set on the endpoint by an administrator.
4. **Data sources.** One per fact a person asks about. Write `description` in a person's words with the
   service's name; the assistant chooses by it. Shape the answer with `select` and `map` so the chosen
   `gadgetType` gets the values it draws (a statistic wants `value` and `label`; a table wants a list of rows).
   Use `updateMode: push` only if the service announces changes; otherwise `poll`.
5. **Gadget types.** One per way of showing a data source, on a built in `@baseType` (`StatisticComponent`,
   `TableComponent`, `LineChartComponent`, ...). Give each an UpperCamelCase `@type` ending in `Gadget`, a
   `semanticTypes` list, its `dataSource`, defaults in `values`, an `icon`, and a `help` slug.
6. **Help pages.** One markdown file per gadget type in `help/`, named by its slug, listed in `contributes.help`
   with `path` (for a folder) or `markdown` (for a manifest registered over HTTP). Say what the gadget shows,
   where the data comes from, and what each command does. Help is what the assistant reads when asked.
7. **Commands and menus** (optional). A command is `<id>.<name>` with a `POST`, `PUT`, or `PATCH` to one of the
   manifest's endpoints and a body with `${data.x}`, `${gadget.x}`, and `${config.x}`. Place it on
   `gadget/header` with a `when` clause that names your capability and the condition
   (`gadget.capability == <id> && data.value == Slow`), so it shows only where it makes sense.
8. **Skills** (optional, `trusted` capabilities only). If answering well takes several steps in a certain order, write them
   as `skills/<name>/SKILL.md` and list the `words` that call for it under `contributes.skills`. Name data views and tools
   by id, say what to do when one is missing, and keep it short. Pick words people use only for this. Set
   `engines.armature` to `^1.4.0`, and measure: a skill nobody needed makes the assistant slower.
9. **Settings** (optional). `contributes.configuration` with a `title` and properties in the dynamic form's
   shape; every value a command reads from `${config.x}` should be a setting with a default.

## Check the manifest first

`.claude/skills/armature-create-capability/scripts/check-manifest.sh <folder>` applies the rules registration does and
lists every problem with its JSON Pointer. It needs Java 25 but no running Armature. It does not reach the service, so
an address that does not answer still shows only when you register.

## Prove it in a local Armature

1. Run the backend (`cd backend && ./mvnw spring-boot:run`) and a host, and sign in as `erin@example.com`, the
   demo's capability administrator.
2. Register: on the Capabilities page, paste the manifest and press Register, or send it as in
   `backend/http/capabilities.http`. A `capability-manifest-invalid` answer lists every problem with a JSON
   Pointer: fix them all and register again. Help pages must be inline (`markdown`) over HTTP.
3. Activate it from its links. `FAILED` says why (a dependency, or `health`); fix the cause and Retry.
4. Open the library: your gadget types are there. Add one, check its value and its Help button, and, if you
   wrote a command, bring the service into the state its `when` clause names and run it from the gadget's menu.
5. Disable it: the types leave the library and the gadget says `capability-unavailable`. Enable it again.

To ship it with Armature itself (as the demo ones are), put the folder under `capabilities/`; the backend
installs or upgrades every folder there at startup, and a test like `CapabilityContributionsApiTest` should
show its contributions arrive and go.

## Done when

- `check-manifest.sh` reports no problems.
- The manifest registers with no problems, activates, and its contributions show in both hosts.
- Every gadget type has a help page, and every command has a `when` clause.
- Disabling it removes everything it added, and enabling it brings it all back.
- No file outside the capability's folder changed (except an allow list entry for an outside address).
