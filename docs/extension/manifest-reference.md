# Capability manifest reference (version 1)

A capability is one JSON document, the manifest, that tells Armature what a service adds to it: where to
reach the service, the data it offers, the gadgets that show that data, the commands it carries out, its
settings, and its help ([ADR-0012](../adr/0012-capability-manifests.md), SPEC-INC-06). The schema is
[`contracts/capabilities/capability-manifest.v1.schema.json`](../../contracts/capabilities/capability-manifest.v1.schema.json);
[`examples/weather.json`](../../contracts/capabilities/examples/weather.json) is a small complete one, and the four
demo capabilities under [`capabilities/`](../../capabilities) are larger.

`POST /capability` checks the whole manifest and refuses it with every problem at once
(`capability-manifest-invalid`, each problem with a JSON Pointer), so a first registration shows everything to
fix. Members not listed here are refused, so a misspelt member is an error, not something quietly ignored.

## The short manifest (MCP servers)

A service that is an MCP server can be registered with two lines (SPEC-INC-07):

```json
{ "id": "status-map",
  "mcpServer": "/demo/mcp/status-map" }
```

`mcpServer` is the server's streamable HTTP address: absolute (its host on `armature.datasource.allowed-hosts`),
or a path on Armature itself. Registering it reads the server and stores the whole manifest it stands for: the
server's `serverInfo.name` as `publisher`, its version (or `0.0.0` when it is not a semantic version), its title
as `displayName`, its `instructions` as `description`, the server under `contributes.mcpServers`, all its tools
under `contributes.tools`, and a gadget type for each tool that ships an MCP App (`@type` from the tool's name,
such as `ShowStatusMapApp`). A short manifest may also say `trust`, `displayName`, `description`, and
`activationEvents`, which win over the server's; nothing else. A server that does not answer refuses the
registration (`mcp-server-unavailable`) and nothing is stored. Registering the two lines again as an upgrade reads
the server again.

## Top level

| Member | Required | What it is |
| --- | --- | --- |
| `@type` | yes | Always `CapabilityManifest`. |
| `id` | yes | The capability's name, lower case words joined by single hyphens (`hosting`, `server-tools`). It prefixes its commands and its help pages, and cannot change: a new id is a new capability. |
| `publisher` | yes | Who publishes it, such as a team or company. |
| `version` | yes | A semantic version (`1.2.0`). Registering a higher version of a registered id upgrades it (`PUT /capability/{id}/manifest`); the demo capabilities upgrade themselves at startup. |
| `displayName` | yes | What people read in the Capabilities page and in messages. |
| `description` | no | One or two sentences on what the service is. |
| `engines.armature` | yes | A semver range of Armature contract versions (`^1.0.0`). A range that misses the running platform's version is refused (`capability-incompatible`). |
| `activationEvents` | no | When to activate the capability ahead of use (below). Using one of its data sources or commands activates it anyway. |
| `capabilityDependencies` | no | Ids of capabilities that must be `ACTIVE` before this one activates. A capability cannot depend on itself. |
| `trust` | no | How far its MCP Apps and tools are trusted: `untrusted` (the default), `limited`, or `trusted` (SPEC-INC-07, decision 3). Only a `trusted` capability may contribute skills. |
| `contributes` | no | What it adds, by contribution point (below and in [`contribution-points.md`](contribution-points.md)). Every member is optional; a manifest may contribute only help. |

### Activation events

| Event | When |
| --- | --- |
| `onStartup` | When Armature starts. |
| `onBoardOpen` | When anyone opens a board's event stream. |
| `onAsk` | When anyone asks the assistant anything. |
| `onAsk:<word>` | When a question contains the word (case ignored), such as `onAsk:hosting`. |
| `onDataSource:<id>` | When a gadget reads the named data source of this capability. |
| `onCommand:<command>` | When the named command of this capability runs. |
| `onEvent:<type>` | When an event of that type is published in Armature: one a capability's service sent (its declared type, such as `onEvent:site.slowed`), or one of Armature's own [domain events](../api/events/README.md) (`onEvent:dev.armature.board.published`). Since engine 1.3.0. |

`onCustomerService` is refused for now: nothing yet tells Armature which services a customer has.

## `contributes.endpoints[]`

Where the service is. Each becomes an endpoint under Configuration, Endpoints while the capability is live,
marked as the capability's, and goes when it goes.

| Member | Required | What it is |
| --- | --- | --- |
| `id` | yes | Not used by another capability; data sources and commands name it. |
| `name` | no | What the Endpoints tab shows. |
| `address` | yes | An absolute URL, or a path on Armature itself (the demo services are `/demo/...`). Addresses outside Armature must be on `armature.datasource.allowed-hosts`, as for any endpoint. |
| `description` | no | A line for the Endpoints tab. |
| `health` | no | A path, starting with `/`, that answers 2xx when the service is up. Activation reads it, and a failure leaves the capability `FAILED` with `capability-unavailable`. Without it, activation does not check the service. |

## `contributes.mcpServers[]`

MCP servers the capability reaches (SPEC-INC-07). Activation checks that each answers `initialize`, and a failure
leaves the capability `FAILED` with `mcp-server-unavailable`.

| Member | Required | What it is |
| --- | --- | --- |
| `id` | yes | Unique in this manifest; tools, data sources, and apps name it. |
| `name` | no | What people read. |
| `url` | yes | The server's streamable HTTP address, absolute (its host on `armature.datasource.allowed-hosts`) or a path on Armature itself. |
| `description` | no | A line about the server. |

## `contributes.agents[]`

A2A agents the capability reaches (SPEC-INC-08). Activation reads each agent's card, and a card that does not
answer, or is not an agent card, leaves the capability `FAILED` with `data-source-unavailable` naming the agent.
Needs `engines.armature` `^1.2.0`.

| Member | Required | What it is |
| --- | --- | --- |
| `id` | yes | Unique in this manifest; `A2aSkillSource` data sources name it. |
| `name` | no | What people read. |
| `card` | yes | The agent card's address, absolute (its host on `armature.datasource.allowed-hosts`) or a path on Armature itself. The card's JSON-RPC `url` must be on the card's own origin or itself allowed. |
| `description` | no | A line about the agent. |

Armature sends no credentials to the agents it calls (yet), so a peer that needs them cannot be used.

## `contributes.events[]`

Events the capability's service sends (SPEC-INC-09). Armature subscribes to them at the service's TMF hub when the
capability is registered and enabled, and unsubscribes when it is disabled or removed; the service delivers them to
`POST /listener/capability/{id}`, signed the [Standard Webhooks](https://www.standardwebhooks.com/) way with the
secret Armature sent when it subscribed. Needs `engines.armature` `^1.3.0`.

| Member | Required | What it is |
| --- | --- | --- |
| `type` | yes | Dotted lower case words, such as `site.slowed`; not declared by another capability. The TMF event's `eventType`. |
| `title` | yes | What people read. |
| `description` | no | When the service sends it. |
| `schema` | no | A JSON Schema (draft 2020-12) for the TMF event's `event` member. An event that does not fit is refused (`invalid-request`). A schema that is not a valid JSON Schema refuses the manifest. |
| `affects` | no | Ids of this manifest's endpoints whose data the event may change. Each gadget and pinned answer reading under one of them is marked stale and refreshed, as the person who placed or pinned it. |
| `hub.endpoint` | yes, with `hub` | One of this manifest's endpoints: the service whose hub delivers the event. |
| `hub.path` | no | The hub's path on that endpoint; `/hub` when absent. |

An event with no `hub` can still be listed (for `onEvent:` and the documentation) and delivered by a hub another
event names. What Armature sends to the hub:

```json
{ "callback": "https://armature.example.com/listener/capability/hosting",
  "query": "eventType=site.changed,site.recovered,site.slowed",
  "secret": "whsec_..." }
```

`callback` and `query` are TMF 630's; `secret` is Armature's addition, so the hub can sign what it sends. The hub
answers with the subscription's `id`, which Armature deletes (`DELETE {hub}/{id}`) when it unsubscribes. A hub on
Armature itself (an endpoint address starting with `/`) is given this backend's own address; any other is given
`armature.capability.callback-base` (the issuer unless set). After a restart Armature subscribes again with a new
secret. What the service delivers is a TMF event:

```json
{ "eventId": "b3c4d5e6-...", "eventTime": "2026-12-26T14:00:00Z", "eventType": "site.slowed",
  "event": { "site": { "id": "site-001", "href": "/demo/hosting/site/site-001", "health": "Slow" } } }
```

Armature answers 204 (also for an `eventId` it has seen before), `401 webhook-signature-invalid` when the signature
does not check out, or `400 invalid-request` when the type is not declared or the event does not fit its schema. It
publishes [`dev.armature.capability.event-received`](../api/events/dev.armature.capability.event-received.md).

## `contributes.tools[]`

Which of a server's tools the capability offers, each named `<prefix>_<tool>` (SPEC-INC-07).

| Member | Required | What it is |
| --- | --- | --- |
| `server` | yes | An MCP server id of this manifest. |
| `prefix` | no | Letters, digits, and `_`; the capability's id with `-` as `_` when left out. |
| `include` | no | Tool names to offer; every tool when left out. |
| `exclude` | no | Tool names never to offer. |

## `contributes.dataSources[]`

Data views the assistant can choose and gadgets can read.

| Member | Required | What it is |
| --- | --- | --- |
| `id` | yes | Not used by another capability. |
| `title` | yes | A short name. |
| `description` | yes | What it tells a person, in their words; the assistant chooses views by it, so name the service and the fact (`whether the online store is fast or slow now`). |
| `gadgetType` | yes | The gadget type that shows it best, such as `StatisticComponent` or `TableComponent`. |
| `values` | no | Property values for that gadget type, by key (`statLabel`). |
| `source` | yes | The data source exactly as a gadget stores it in `properties.dataSource`: `@type` (`RestSource`, `StaticJsonSource`, `McpToolSource`, or `A2aSkillSource`), `endpoint.id` (an endpoint of this manifest) and `path` for REST, `server` (an MCP server of this manifest), `tool`, and `arguments` for MCP (the tool's structured result, or its text read as JSON), `agent` (an agent of this manifest), `skill`, and `input` for A2A (the first data artifact of the agent's completed task, or its text read as JSON), then `select`, `map`, `updateMode` (`push` works only for REST). Armature adds `capability` and `view` to it, so a gadget that reads it is known to be the capability's. |

## `contributes.gadgets[]`

Gadget types for the library. A contributed type is a built in element with its own name, title, defaults,
data, and help; drawing something new needs a new element in `@armature/elements` (see the
`armature-add-gadget` skill).

| Member | Required | What it is |
| --- | --- | --- |
| `@type` | yes | The type's name, UpperCamelCase (`SiteHealthGadget`), not a built in type's name and not another capability's. |
| `@baseType` | one of the two | The built in componentType that draws it (`StatisticComponent`). |
| `app` | one of the two | The MCP App that draws it instead (SPEC-INC-07): `server` (an MCP server id of this manifest), `tool` (whose `ui://` resource is the view and whose result is its data), `arguments` for the tool, and `origins` the view may reach (`https://tiles.example.org`) when the trust level and the resource allow it. |
| `title` | yes | The library card's title. |
| `subtitle` | no | The card's second line. |
| `description` | yes | What it shows. |
| `semanticTypes` | no | The kinds of information it shows (`kpi`, `trend`, `comparison`, `composition`, `detail`, `narrative`); the assistant chooses gadgets by these. |
| `dataSource` | no | A data source id of this manifest; a new gadget of the type reads it. |
| `values` | no | Default property values, by key. |
| `help` | no | The slug of one of this manifest's help pages; the gadget's Help button opens it. |
| `icon` | no | A Material icon ligature name (`speed`). |

Every contributed type has the card setting **Transparent background** (`transparentBackground`, false unless
`values` says otherwise), as every built in type does: its base type's entry, or the app gadget's, brings it.

## `contributes.commands[]`

Actions a gadget can offer. A command does nothing until a menu places it.

| Member | Required | What it is |
| --- | --- | --- |
| `command` | yes | `<capability id>.<name>`, such as `hosting.openTicket`. |
| `title` | yes | The menu item's words. |
| `request.method` | yes | `POST`, `PUT`, or `PATCH`: a command changes something. |
| `request.endpoint` | yes | An endpoint id of this manifest. |
| `request.path` | yes | A path on that endpoint, starting with `/`. |
| `request.body` | no | Any JSON. Text may hold `${data.<member>}` (the gadget's value), `${gadget.<key>}` (`title`, `type`, `id`, ...), and `${config.<setting key>}`; a text that is only one placeholder keeps the value's type, and a missing key becomes empty. |

Running a command answers a `CommandResult` with the service's status and body. A service that refuses or fails
is `command-failed`; a command the gadget does not offer now is `command-not-offered`.

## `contributes.menus`

Where commands show, by location. The only location in version 1 is `gadget/header`; others are refused, so a
manifest cannot place a command where nothing would show it.

| Member | Required | What it is |
| --- | --- | --- |
| `command` | yes | A command of this manifest. |
| `when` | no | A clause that must hold for the item to show (below). Without it, the item shows on every gadget, which is rarely wanted. |
| `group` | no | A group name, for a later ordering of items. |

The person also needs `board:edit` on the gadget's board: a viewer is offered no commands.

### `when` clauses

The part of VS Code's clause language that a gadget menu needs: `==`, `!=`, `&&`, `||`, `!`, parentheses, keys,
and literals. On the right of a comparison a bare word is text (`gadget.type == SiteHealthGadget`); quote
text that has spaces. A key on its own holds when it has a value that is not `false`, `0`, or empty. A clause that
cannot be read is refused at registration, with the place it went wrong.

| Key | Value |
| --- | --- |
| `gadget.type` | A contributed type's name, else the componentType. |
| `gadget.componentType` | The element that draws it. |
| `gadget.capability` | The capability whose data source the gadget reads, if any. |
| `gadget.dataSource` | The data view it reads (a contributed source's `id`). |
| `gadget.title`, `gadget.id` | The gadget's title and id. |
| `board.state`, `board.title` | The board's state (`DRAFT`, `PUBLISHED`, ...) and title. |
| `data.<member>` | A member of the gadget's value, or of its first row when the value is a list. |

## `contributes.configuration`

Settings an administrator changes on the Capabilities page or with `PATCH /capability/{id}/configuration`.
Commands read them as `${config.<key>}`.

| Member | Required | What it is |
| --- | --- | --- |
| `title` | yes | The settings form's title. |
| `properties[].key` | yes | Dotted lower camel case, unique in the manifest (`hosting.ticketSeverity`). |
| `properties[].label` | yes | The field's label. |
| `properties[].controlType` | yes | `textbox`, `textarea`, `number`, `checkbox`, `dropdown`, or `section` (a heading, no value). |
| `properties[].value` | no | The default. |
| `properties[].required` | no | Whether it must have a value. |
| `properties[].order` | no | Where it comes in the form. |
| `properties[].options` | for `dropdown` | `{ "key", "value" }` pairs: the stored key and the words shown. |
| `properties[].schema.type` | no | `string`, `number`, or `boolean`; a changed value must fit it. |

## `contributes.help[]`

Help pages, served at `/help/capabilities/<capability id>-<slug>` while the capability is live.

| Member | Required | What it is |
| --- | --- | --- |
| `slug` | yes | Unique in the manifest; a gadget type's `help` names it. |
| `title` | yes | The page's title. |
| `markdown` | one of | The page itself. A manifest registered over HTTP must inline its pages. |
| `path` | one of | A file inside the capability's folder (`help/site-health.md`), for capabilities installed from a folder, as the demo ones are. Not both. |

## `contributes.skills[]`

Steps the assistant follows for some requests (SPEC-INC-13, [ADR-0035](../adr/0035-skills-only-from-trusted-capabilities.md)).
When a signed in person's request has one of a skill's words, the skill's steps are added to what the assistant is told
for that turn; when several skills match, only the one with the most words is. A skill adds no tool and no permission.
Needs `trust: trusted` and `engines.armature` `^1.4.0`.

| Member | Required | What it is |
| --- | --- | --- |
| `name` | yes | Unique in the manifest, and the `name` in the skill's front matter. |
| `words` | yes | Single words, matched whole and in any case, such as `slowdown`. Leave out words people use for other things. |
| `markdown` | one of | The `SKILL.md`: front matter with `name` and `description`, then at most 3,000 characters of steps. |
| `path` | one of | The file inside the capability's folder (`skills/investigate-slowdown/SKILL.md`), as for help pages. Not both. |

Name the data views and tools to use by their ids. Scripts and other files beside a `SKILL.md` are not read.

## What registration checks besides the schema

Registration also refuses, as `capability-manifest-invalid`, an endpoint id, data source id, or gadget type that
another registered capability already contributes, a gadget type named like a built in one, and a `@baseType`
that is not built in, so nothing is ever shadowed silently.

A manifest that registers can still fail to activate: a dependency that is not active, a service whose
`health` path fails, an MCP server that does not answer, or an agent whose card does not answer. The capability is then `FAILED` with the reason, and `arm:retry` tries again once it is
fixed.
