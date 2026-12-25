# SPEC-INC-06: Capability manifests

Status: **decided on 2026-12-25 under [ADR-0025](../../docs/adr/0025-increments-proceed-without-approval.md).**
The decisions below were taken as recommended. Started from `d48b193` (INC-05 complete, PR #41).

The plan's INC-06: "Manifest JSON Schema, `CapabilityRegistry`, capability lifecycle, activation events,
`contributes` for gadgets, commands, menus with `when`, configuration, help; UI contribution renderer; the
four demo services repackaged as capabilities."

Expected outcome (plan): "Registering the Fiber capability adds its connection health gadget, its repair
ticket menu item on degraded connections, and its help, with no Armature release; disabling it removes them
cleanly." Documentation: `extension/manifest-reference.md`, contribution point catalog, sequence *capability
activation*, capability lifecycle SVG. Skills introduced: `armature-create-capability`, `armature-add-gadget`.

## Goal and vision outcome

**Consolidation** (plan, vision): adding a service to Armature should be a manifest, not a portal. Until now
the four demo services are wired into the backend by hand: their endpoints, their data views, and the
*Customer services* board are Java code in the `demo` module, and a new gadget type means a new
`library.json` entry in every host. After INC-06 a service describes itself in a manifest (identity,
`engines`, `activationEvents`, `contributes`), an administrator registers it, and its gadget types, data
sources, commands, menu items, settings, and help appear in every host and to the assistant; disabling it
takes them away again. The four demo services become the first four capabilities, so the demo proves the
claim rather than asserting it, and INC-07 (MCP capabilities) adds a second way to discover a manifest
without changing what a capability is.

## Split (Decision 1)

| Part | Scope | Demo |
| --- | --- | --- |
| **06a** | Manifests and the registry: the manifest JSON Schema in `contracts/capabilities/`; the `capability` module with `CapabilityManifest`, `ManifestValidator` (shape, ids, `engines` range, `when` clauses), the capability lifecycle behind `LifecycleEngine`, `CapabilityRegistry`, storage (in memory and JDBC), `/capability` with state gated links, problems and help pages, a demo Capability Admin | API test: register a manifest, read it back `INACTIVE` with `activate` and `disable`; an incompatible manifest is refused with a problem and nothing is stored |
| 06b | Contributions on the server: activation (`onStartup`, `onBoardOpen`, `onAsk`, and the implicit `onDataSource:` and `onCommand:`), contributed endpoints, data sources (data views), gadget types (`GET /gadgetType`), and help (`/help/capabilities/...`); placed gadgets of a capability that is gone answer `capability-unavailable`; the four demo services repackaged as manifests in `capabilities/`, replacing `DemoDataViews` and the endpoint seeding | API test: the demo starts with four capabilities, the *Customer services* board reads through them; disabling Fiber removes its gadget type, data view, and help, and its placed gadget answers `capability-unavailable` |
| 06c | Commands, menus, and configuration on the server: the `when` clause interpreter, `arm:command` links on a gadget's data where the clause holds, `POST /gadgetInstance/{id}/command/{command}` sending the command's request to its endpoint, `GET`/`PATCH /capability/{id}/configuration`; Fiber's *Open a repair ticket* command on degraded connections | API test: the Fiber gadget offers *Open a repair ticket* only during the outage; running it opens a TMF621 ticket with the configured severity |
| 06d | Web contributions: core's `CapabilityClient`, contributed gadget types in the library, the command menu in the gadget header, contributed help in the help panel, in React and Angular; conformance scenario | Conformance in both hosts: the Fiber gadget type is in the library, its menu offers the repair ticket on a degraded connection, and both go when the capability is disabled |
| 06e | Administration and docs: the capabilities page in both hosts (list, lifecycle links, register a manifest, settings in the existing dynamic form); `docs/extension/manifest-reference.md`, the contribution point catalog, sequence *capability activation*; skills `armature-create-capability` and `armature-add-gadget`; INC-06 report and summary | Conformance in both hosts: disable and enable Fiber from the page, change its ticket severity |

Each part is one branch and pull request (`inc/06a-manifests` and so on), merged on green checks.

## The manifest (version 1)

```json
{
  "@type": "CapabilityManifest",
  "id": "fiber",
  "publisher": "armature-demo",
  "version": "1.0.0",
  "displayName": "Fiber",
  "description": "Connection health, outages, and repair tickets for fiber lines.",
  "engines": { "armature": "^1.0.0" },
  "activationEvents": ["onBoardOpen", "onAsk:fiber"],
  "capabilityDependencies": [],
  "contributes": {
    "endpoints": [{ "id": "demo-fiber", "name": "Fiber (demo)", "address": "/demo/fiber", "health": "/service" }],
    "dataSources": [{ "id": "fiber-connection", "title": "Fiber connection", "description": "...",
      "gadgetType": "StatisticComponent", "values": { "statLabel": "Main office fiber" },
      "source": { "@type": "RestSource", "endpoint": { "id": "demo-fiber" }, "path": "/service", "select": "/0",
        "map": { "value": "/serviceCharacteristic/0/value", "label": "/name" }, "updateMode": "push" } }],
    "gadgets": [{ "@type": "ConnectionHealthGadget", "@baseType": "StatisticComponent", "title": "Connection health",
      "description": "...", "semanticTypes": ["kpi"], "dataSource": "fiber-connection", "help": "connection-health" }],
    "commands": [{ "command": "fiber.openTicket", "title": "Open a repair ticket",
      "request": { "method": "POST", "endpoint": "demo-fiber", "path": "/troubleTicket",
        "body": { "description": "${data.label} is ${data.value}", "severity": "${config.fiber.ticketSeverity}" } } }],
    "menus": { "gadget/header": [{ "command": "fiber.openTicket",
      "when": "gadget.type == ConnectionHealthGadget && data.value == Down" }] },
    "configuration": { "title": "Fiber", "properties": [{ "key": "fiber.ticketSeverity", "label": "Repair ticket severity",
      "controlType": "dropdown", "value": "major", "options": [{ "key": "minor", "value": "Minor" }] }] },
    "help": [{ "slug": "connection-health", "title": "Connection health", "markdown": "..." }]
  }
}
```

## Scope of INC-06a

1. **Contract.** `contracts/capabilities/capability-manifest.v1.schema.json` (JSON Schema 2020-12) describes the
   manifest above; `contracts/capabilities/examples/` holds a valid and an invalid example. A test keeps the
   schema and the Java model naming the same members.
2. **The `capability` module** (allowed dependencies `identity`, `lifecycle`, `patterns`, `problem`, `tmf`; 06b
   adds the modules it contributes to). `CapabilityManifest` and its parts as records read with Jackson.
3. **Validation** (decision 3), in house: `ManifestValidator` checks required members, the id and slug
   patterns (`[a-z0-9]+(-[a-z0-9]+)*`; command ids `<capability>.<name>`), `version` as semver, unique ids
   within the manifest, menu entries naming declared commands, known menu locations (`gadget/header`), known
   activation events, that a gadget's `dataSource` and a data source's endpoint are declared, and that every
   `when` clause parses. Every failure is a field problem (JSON Pointer) in one `capability-manifest-invalid`
   (422). `SemverRange` checks `engines.armature` (`^`, `~`, exact, `>=`, `x` ranges) against the platform's
   contract version `armature.capability.engine-version` (default `1.0.0`); a miss is
   `capability-incompatible` (422). An invalid or incompatible manifest is refused, not stored.
4. **`when` clauses** (decision 4): `WhenClause.parse` builds an expression tree (Interpreter pattern):
   `==`, `!=`, `&&`, `||`, `!`, parentheses, context keys (`gadget.type`, `data.value`), and literals (quoted
   strings, numbers, `true`, `false`, and bare words on the right of a comparison, as in VS Code). 06a parses
   and refuses bad clauses; 06c evaluates them.
5. **Lifecycle** (decision 5). `CapabilityState` (sealed, State pattern) and `CapabilityLifecycle implements
   LifecycleEngine`: `DISCOVERED` (initial), `VALIDATED`, `INACTIVE`, `ACTIVATING`, `ACTIVE`, `FAILED`, `DISABLED`;
   events `VALIDATE` (DISCOVERED to VALIDATED), `INSTALL` (VALIDATED to INACTIVE), `ACTIVATE` (INACTIVE to
   ACTIVATING), `SUCCEED` (ACTIVATING to ACTIVE), `FAIL` (ACTIVATING to FAILED), `RETRY` (FAILED to
   ACTIVATING), `DISABLE` (INACTIVE, ACTIVE, or FAILED to DISABLED), `ENABLE` (DISABLED to INACTIVE). A test
   checks states and events agree and writes `docs/architecture/state/capability.puml`.
6. **The registry.** `CapabilityRegistry` registers (`DISCOVERED`, validated, `VALIDATED`, then `INACTIVE`, in
   one call), upgrades (a new version of a registered id: validated again, back to `INACTIVE` unless
   `DISABLED`), activates, retries, disables, enables, and unregisters (only when `INACTIVE`, `FAILED`, or
   `DISABLED`). It publishes `CapabilityStateChanged` (an in process event, not a domain event yet: decision
   9) for 06b. In 06a activation succeeds at once; 06b gives it checks.
7. **Storage.** `CapabilityRepository` port; in memory adapter (default) and Spring Data JDBC on the
   `postgres` profile (`V9__capability.sql`, the manifest and configuration as JSONB); one contract test for
   both.
8. **The resource.** `GET /capability` (TMF 630 query rules; any signed in person, since contributions are
   for everyone) and `GET /capability/{id}`: `{ id, href, @type: "Capability", publisher, version,
   displayName, description, state, failure?, activationEvents, contributes (counts per point), manifest,
   registeredAt, lastUpdate, _links }`. `POST /capability` (body: the manifest) registers, `201` with
   `Location`; `PUT /capability/{id}/manifest` upgrades; `POST /capability/{id}/activate`, `/retry`,
   `/disable`, `/enable`; `DELETE /capability/{id}`. Writes need `capability:manage` (platform scope). Links
   `arm:activate`, `arm:retry`, `arm:disable`, `arm:enable`, `arm:unregister` appear when the state accepts the
   event and the actor may manage capabilities (ADR-0004).
9. **Problems:** `capability-manifest-invalid` (422, field problems), `capability-incompatible` (422),
   `capability-already-registered` (409, remedy: the registered capability), with help pages and catalog
   entries. Transitions a state refuses answer the existing `transition-not-allowed`.
10. **Identity:** demo user `erin@example.com` holds Capability Admin, so the demo can manage capabilities
    without being Platform Admin.
11. **Docs:** link relations `activate`, `retry`, `disable`, `enable`, `unregister`, `capability` with help pages;
    `docs/api/tmf630-conformance.md` gets `/capability`; state SVG; module diagrams; `.http` walkthrough;
    `capabilities/README.md` and `contracts/README.md` updated.

Out of scope for 06a: anything a capability contributes.

## Scope of INC-06b

1. **Contribution ports, owned by the modules they extend** (decision 6): `DataViewProvider` (exists, now
   read on every lookup), `GadgetTypeProvider` (agent: `GadgetLibrary` merges `library.json` with contributed
   types), `HelpPageProvider` (help: a composite `HelpCatalog` adds section `capabilities`), `DataSourceGuard`
   (datasource: asked before a gadget's source is read), `EndpointContributions` (datasource: contributed
   endpoints, read by `RestSource` beside the endpoint store). The `capability` module implements them from
   the registry; no other module depends on `capability`.
2. **Which contributions are live** (decision 7): a capability's contributions are offered while it is
   `INACTIVE`, `ACTIVATING`, or `ACTIVE`, as VS Code offers an extension's contributions before it activates;
   `DISABLED`, `FAILED`, and unregistered capabilities contribute nothing.
3. **Activation** (decision 8): `onStartup` activates when the application is ready (and at registration);
   `onBoardOpen` when anyone opens a board's event stream (the stream module publishes `BoardStreamOpened`);
   `onAsk` and `onAsk:<word>` when the assistant is asked, `<word>` matched as a whole word in the question
   (the agent publishes `AssistantAsked`); the implicit `onDataSource:<id>` when a placed gadget reads one of
   its data sources, and `onCommand:<command>` (06c). Activating first activates the capability's
   dependencies, then calls each endpoint's `health` path; any failure moves it to `FAILED` with the problem.
4. **Contributed types and views.** A gadget contribution becomes a library entry: the base type's entry with
   the contribution's `title`, `subtitle`, `description`, `semanticTypes`, and property values, plus `type`
   (the contributed name), `capability`, and `helpTopic`. `componentType` stays the base type, so every host
   draws it with an element it already has (decision 10). When it names a data source, a new gadget of the
   type is bound to it. `GET /gadgetType` lists every type, built in and contributed (TMF 630 query rules).
   A data source contribution becomes a `DataView` whose source carries `capability`.
5. **Placed gadgets** (decision 11): a gadget whose source carries a capability that contributes nothing
   answers `capability-unavailable` (503, remedy: the capability, for those who may manage it). Nothing on
   anyone's board is deleted.
6. **The four demo capabilities:** `capabilities/{fiber,5g,devices,billing}/manifest.json` with their help
   pages beside them (`help/*.md`, inlined when read from a folder: decision 12). The build copies them to
   `classpath:capabilities/`; the demo module registers them at startup as the platform (upgrading on a
   newer version), and builds the *Customer services* board from their data views as before. `DemoDataViews`
   and the endpoint seeding in `DemoSetup` go. Fiber contributes `ConnectionHealthGadget`; each other service
   one gadget type of its own (`UsageTrendGadget`, `DeviceStatusGadget`, `ChargesGadget`).
7. **Docs:** problem `capability-unavailable`; component C4 view `capabilities`; module diagrams.

## Scope of INC-06c

1. **Evaluating `when`.** `WhenContext` for `gadget/header`: `gadget.type`, `gadget.componentType`,
   `gadget.capability`, `gadget.title`, `board.state`, and `data.<member>` from the gadget's shaped value when it
   is an object (or its first row when it is a list of objects).
2. **Links** (decision 13): `GET /gadgetInstance/{id}/data` gains one `arm:command` link per contributed menu
   entry whose capability is live, whose clause holds, and for which the actor holds `board:edit` on the
   gadget's board, with `name` (the command) and `title`. Through a `GadgetDataLinks` port in `datasource`.
3. **Running a command:** `POST /gadgetInstance/{id}/command/{command}` checks the same three things, fires
   `onCommand:<command>`, fills the request body's `${data.x}`, `${gadget.x}`, and `${config.x}` placeholders,
   sends it to the command's endpoint through the same address allow list as `RestSource`, and answers
   `{ @type: "CommandResult", command, title, status, resource? }`. Problems `command-not-offered` (409) and
   `command-failed` (502).
4. **Configuration:** `GET /capability/{id}/configuration` (`{ title, properties, values }`, properties in the
   dynamic form's shape) and `PATCH` (merge patch, `capability:manage`): values checked against the declared
   properties (known key, `schema.type`, `options`). Defaults come from each property's `value`. Link
   `arm:configuration` on the capability.
5. **Fiber:** `fiber.openTicket` on `gadget/header` when the connection is `Down`, opening a TMF621 ticket with
   `fiber.ticketSeverity` (default `major`). Devices: `devices.reboot` is out of scope (the mock has no reboot).
6. **Docs:** relations `command`, `configuration`; problems; sequence *run a contributed command* is part of
   06e's *capability activation*.

## Scope of INC-06d

1. **Core:** `CapabilityResource`, `GadgetTypeResource`, `CapabilityClient` (`gadgetTypes`, `commands` from a
   gadget data response, `run` following `arm:command`, `list`, `follow` for lifecycle links,
   `configuration`, `configure`), contributed help reader; fake board server learns capabilities, gadget
   types, and commands.
2. **Hosts, React and Angular alike:** the library adds the server's contributed types when the host is
   connected (and drops them when the capability goes); the gadget header shows a menu of the gadget's
   `arm:command` links and reports the result; the help panel reads a contributed type's help from
   `/help/capabilities/...`.
3. **Conformance:** *a capability's contributions come and go* in both hosts.

## Scope of INC-06e

1. **Hosts:** a *Capabilities* page (sidenav, shown when the server offers capability links): each capability
   with its state and contribution counts, buttons from its links, a register form taking a manifest, and its
   settings in the existing dynamic form.
2. **Docs:** `docs/extension/manifest-reference.md` (every member, from the schema), the contribution point
   catalog (`docs/extension/contribution-points.md`), sequence *capability activation*, the plan's INC-06 entry
   checked, `docs/extension/README.md`.
3. **Skills:** `armature-create-capability` (a manifest folder, help pages, validation by registering it in a
   local Armature) and `armature-add-gadget` (a built in gadget element and its `library.json` entry, or a
   contributed type on an existing element).
4. **Report:** INC-06e with the INC-06 summary.

## Decisions taken

1. **Five parts,** each aimed at under about 1,500 changed lines (guardrail 6), in the order registry,
   contributions, commands, web contributions, administration and docs, so every merge leaves everything
   working.
2. **The manifest follows the plan's shape** with three changes: a data source contribution is a data view
   (`id`, `title`, `description`, `gadgetType`, `values`) with its `source` nested, because INC-05 made the view
   the unit the assistant answers from (SPEC-INC-05, decision 2); `endpoints` is a contribution point, because a
   REST source needs an address and the manifest is where a service says where it is; and `help` is a list of
   pages, each inline (`markdown`) or, in a capability folder, a `path`.
3. **No JSON Schema library.** The dependency policy lists none, and the validator must give field problems in
   the platform's own words, so it is written in house. The schema is still the contract for other teams and
   their editors; a test keeps the two naming the same members.
4. **A small `when` language, in house,** with the VS Code operators a gadget menu needs. Clauses are parsed at
   registration, so a typo is a refused manifest rather than a menu item that never shows.
5. **The plan's seven states and two more events.** `ENABLE` (DISABLED back to INACTIVE) and unregistering are
   added: the plan gives no way back from `DISABLED`, and an administrator needs one. `DISCOVERED` and
   `VALIDATED` pass in one call when a manifest is registered over HTTP; they become visible when INC-07
   discovers manifests from MCP servers.
6. **Contribution ports belong to the extended modules** (dependency inversion): agent, help, and datasource
   do not know capabilities exist; `capability` depends on them. This keeps the module graph acyclic and lets
   INC-07 contribute through the same ports.
7. **Contributions are live before activation,** as in VS Code: a capability's gadget types, menus, and help
   are offered once it is registered, and using one activates it. Activation is where a capability proves it
   works (dependencies, endpoint health); a capability that cannot is `FAILED`, and its contributions go.
8. **Activation events implemented:** `onStartup`, `onBoardOpen`, `onAsk`, `onAsk:<word>`, and the implicit
   `onDataSource:` and `onCommand:`. `onCustomerService:` (the plan's example) is refused for now: nothing
   models which services a customer has, so it would never fire; the report says so.
9. **Capability changes are in process events, not domain events** with schemas yet: nothing outside the
   process listens, and INC-09 (events and channels) decides which events leave it.
10. **A contributed gadget type is an existing element with its own defaults** (`@baseType`), not new code
    shipped by the capability. That is what "no Armature release" can honestly mean in INC-06; gadgets with
    their own code arrive as MCP App resources in INC-07 (the plan's `ui://` entry).
11. **Disabling removes contributions, never people's gadgets.** A placed gadget of a disabled capability stays
    on its board and says why it has no data (`capability-unavailable`); enabling the capability brings it
    back. Deleting gadgets on an administrator's switch would destroy boards that cannot be restored.
12. **Manifests in `capabilities/` keep help in markdown files** beside the manifest, as the plan's example
    does; reading a folder inlines them. A manifest registered over HTTP must carry its pages inline, so
    Armature never fetches a path from a request.
13. **The server evaluates `when` and offers each command as a link** on the gadget's data. The plan says the
    server is authoritative for both visibility and permission; one link per command that is both visible
    and permitted keeps hosts free of a second evaluator, and a host shows exactly the links it gets.
14. **Running a command needs `board:edit`** on the gadget's board: a command acts in the outside service on
    behalf of the board's people, which is more than reading it.
15. **06a stays one part at about 3,900 changed lines** (amended while building it), over guideline 6's
    1,500. About 1,150 are the spec, the schema, the walkthrough, and help pages, and 600 are tests; the code
    is about 2,200, much of it the validator and the lifecycle's states. Splitting the registry from its
    validation would ship a registry that stores any manifest, which cannot be demonstrated honestly. The
    report says so.
16. **The Capabilities page is a tab of the Configuration dialog** (amended while building 06e), beside
    Endpoints, not a page of its own in the sidenav. Both hosts have no routed pages but home and login, the
    dialog is where administrators already change endpoints (which capabilities now contribute), and the
    Angular dev proxy matches by prefix, so a `/capabilities` route would have been sent to the backend's
    `/capability`. The tab shows to anyone signed in; what each person may do comes from the links.
