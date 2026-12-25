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

## Top level

| Member | Required | What it is |
| --- | --- | --- |
| `@type` | yes | Always `CapabilityManifest`. |
| `id` | yes | The capability's name, lower case words joined by single hyphens (`fiber`, `device-management`). It prefixes its commands and its help pages, and cannot change: a new id is a new capability. |
| `publisher` | yes | Who publishes it, such as a team or company. |
| `version` | yes | A semantic version (`1.2.0`). Registering a higher version of a registered id upgrades it (`PUT /capability/{id}/manifest`); the demo capabilities upgrade themselves at startup. |
| `displayName` | yes | What people read in the Capabilities page and in messages. |
| `description` | no | One or two sentences on what the service is. |
| `engines.armature` | yes | A semver range of Armature contract versions (`^1.0.0`). A range that misses the running platform's version is refused (`capability-incompatible`). |
| `activationEvents` | no | When to activate the capability ahead of use (below). Using one of its data sources or commands activates it anyway. |
| `capabilityDependencies` | no | Ids of capabilities that must be `ACTIVE` before this one activates. A capability cannot depend on itself. |
| `contributes` | no | What it adds, by contribution point (below and in [`contribution-points.md`](contribution-points.md)). Every member is optional; a manifest may contribute only help. |

### Activation events

| Event | When |
| --- | --- |
| `onStartup` | When Armature starts. |
| `onBoardOpen` | When anyone opens a board's event stream. |
| `onAsk` | When anyone asks the assistant anything. |
| `onAsk:<word>` | When a question contains the word (case ignored), such as `onAsk:fiber`. |
| `onDataSource:<id>` | When a gadget reads the named data source of this capability. |
| `onCommand:<command>` | When the named command of this capability runs. |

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

## `contributes.dataSources[]`

Data views the assistant can choose and gadgets can read.

| Member | Required | What it is |
| --- | --- | --- |
| `id` | yes | Not used by another capability. |
| `title` | yes | A short name. |
| `description` | yes | What it tells a person, in their words; the assistant chooses views by it, so name the service and the fact (`whether the main office fiber connection is up or down now`). |
| `gadgetType` | yes | The gadget type that shows it best, such as `StatisticComponent` or `TableComponent`. |
| `values` | no | Property values for that gadget type, by key (`statLabel`). |
| `source` | yes | The data source exactly as a gadget stores it in `properties.dataSource`: `@type` (`RestSource` or `StaticJsonSource`), `endpoint.id` (an endpoint of this manifest), `path`, `select`, `map`, `updateMode`. Armature adds `capability` and `view` to it, so a gadget that reads it is known to be the capability's. |

## `contributes.gadgets[]`

Gadget types for the library. A contributed type is a built in element with its own name, title, defaults,
data, and help; drawing something new needs a new element in `@armature/elements` (see the
`armature-add-gadget` skill).

| Member | Required | What it is |
| --- | --- | --- |
| `@type` | yes | The type's name, UpperCamelCase (`ConnectionHealthGadget`), not a built in type's name and not another capability's. |
| `@baseType` | yes | The built in componentType that draws it (`StatisticComponent`). |
| `title` | yes | The library card's title. |
| `subtitle` | no | The card's second line. |
| `description` | yes | What it shows. |
| `semanticTypes` | no | The kinds of information it shows (`kpi`, `trend`, `comparison`, `composition`, `detail`, `narrative`); the assistant chooses gadgets by these. |
| `dataSource` | no | A data source id of this manifest; a new gadget of the type reads it. |
| `values` | no | Default property values, by key. |
| `help` | no | The slug of one of this manifest's help pages; the gadget's Help button opens it. |
| `icon` | no | A Material icon ligature name (`router`). |

## `contributes.commands[]`

Actions a gadget can offer. A command does nothing until a menu places it.

| Member | Required | What it is |
| --- | --- | --- |
| `command` | yes | `<capability id>.<name>`, such as `fiber.openTicket`. |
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
and literals. On the right of a comparison a bare word is text (`gadget.type == ConnectionHealthGadget`); quote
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
| `properties[].key` | yes | Dotted lower camel case, unique in the manifest (`fiber.ticketSeverity`). |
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
| `path` | one of | A file inside the capability's folder (`help/connection-health.md`), for capabilities installed from a folder, as the demo ones are. Not both. |

## What registration checks besides the schema

Registration also refuses, as `capability-manifest-invalid`, an endpoint id, data source id, or gadget type that
another registered capability already contributes, a gadget type named like a built in one, and a `@baseType`
that is not built in, so nothing is ever shadowed silently.

A manifest that registers can still fail to activate: a dependency that is not active, or a service whose
`health` path fails. The capability is then `FAILED` with the reason, and `arm:retry` tries again once it is
fixed.
