# Contribution points

A contribution point is a place in Armature that a capability can add to. Each member of a manifest's
`contributes` is one point; [`manifest-reference.md`](manifest-reference.md) lists their members. This page says
what each point changes, where you see it, and which port carries it, so a new point can be added the same way.

## When contributions show

A capability contributes while it is `INACTIVE`, `ACTIVATING`, or `ACTIVE`: registered and not switched off.
`REGISTERED`, `FAILED`, and `DISABLED` capabilities contribute nothing, and an unregistered one is gone. Every point
reads the registry when asked, so a change of state shows at the next request, with no restart and no cache to
clear. A gadget left on a board after its capability goes stays there and says why it is empty
(`capability-unavailable`) until the capability returns.

![The capability lifecycle](../architecture/state/capability.svg)

## The points

| Point | What it adds | Where you see it | Port (module) |
| --- | --- | --- | --- |
| `endpoints` | Endpoints, marked with the capability | Configuration, Endpoints; data sources and commands reach the service through them | `CapabilityEndpoints` keeps the `EndpointStore` (datasource) in step |
| `mcpServers` | MCP servers the capability reaches (INC-07) | Checked at activation; `McpToolSource` data sources, `tools`, and app gadgets name them | `McpConnections` (mcpclient) |
| `agents` | A2A agents the capability reaches (INC-08) | Checked at activation (the card is read); `A2aSkillSource` data sources name them | `A2aPeers` (a2aclient) |
| `events` | Events the service sends, delivered by webhook from its TMF hub (INC-09) | Subscribed at the service's hub while the capability is registered and enabled; each event marks the data it `affects` stale and can activate capabilities (`onEvent:`) | `CapabilityWebhooks` and `CapabilityEvents` (capability) publish `ExternalDataChanged` (datasource) |
| `tools` | A server's tools, prefixed and filtered (INC-07) | The assistant's tools for a signed in person (read only ones unless the capability is `trusted`); `GET /capability/{id}/tool` | `ContributedToolProvider` (agent) |
| `dataSources` | Data views, each a data source a gadget stores | The assistant chooses among them to answer (`answer_with_gadget`, `compose_board`); gadgets read them through `arm:data` | `DataViewProvider` (datasource) |
| `gadgets` | Gadget types on a built in element, with defaults, a data source, and help; or, with `app`, drawn by a server's MCP App (INC-07) | The library in both hosts (`GET /gadgetType`); the gadgets the assistant places; an app gadget's view in a sandboxed frame, held to the capability's `trust` (`arm:app`, ADR-0030) | `GadgetTypeProvider` (agent) |
| `commands` and `menus` | Actions a gadget offers when a `when` clause holds | The gadget header's *Commands* menu; `arm:command` links on the gadget's data; `POST /gadgetInstance/{id}/command/{command}` | `GadgetDataLinks` (datasource) |
| `configuration` | Settings, with defaults | The Capabilities page; `GET` and `PATCH /capability/{id}/configuration` (`arm:configuration`); `${config.x}` in commands | `CapabilitySettings` (capability) |
| `help` | Help pages | A contributed gadget's Help button; `/help/capabilities/<capability>-<slug>` | `HelpPageProvider` (help) |
| `skills` | Steps the assistant follows for requests with certain words, from `trusted` capabilities only (INC-13) | The assistant's answers; the Capabilities page's summary | `AssistantSkillProvider` (agent) |

Two more pieces make the points safe rather than adding to them:

- **`DataSourceGuard`** (datasource), implemented by `CapabilityGuard`: before a source that names a capability is
  read, an inactive capability is activated (the implicit `onDataSource:` event) and an unavailable one refuses the
  read with `capability-unavailable`.
- **Activation events**: `AssistantAsked` (agent) and `BoardStreamOpened` (stream) are published where they happen,
  and `ActivationEvents` (capability) activates every capability that asked for them.

## How the hosts take part

The web hosts know no capability by name. `@armature/core`'s `CapabilityClient` reads what the server offers
and both hosts draw it the same way:

- the library adds `contributedTypes()` while signed in, and reads them again when it opens;
- a gadget's header shows `commandsOf(data)` as a menu and `commandOutcome` after one runs;
- a contributed type's help topic starts with `capabilities/`, and the help panel reads it from the server;
- the Capabilities page lists `list()`, offers the steps in each capability's links (`lifecycleSteps`), registers a
  manifest, and edits `configuration()` in the dynamic form.

## Adding a contribution point

1. **Name the member** under `contributes` and add it to the schema, `CapabilityManifest`, and
   `ManifestValidator` (its members and every cross reference it makes, with a JSON Pointer for each problem).
2. **Write the port in the module that owns the place**, not in the capability module: an interface that module
   reads (as `HelpPageProvider` is the help module's), with no knowledge of capabilities. Spring Modulith keeps
   the dependency one way: the capability module implements ports; nothing depends on it.
3. **Implement it in `CapabilityContributions`** from `live()` capabilities only, so state changes show at once.
4. **Show it in the hosts** through `CapabilityClient`, from links or resources, never from a capability's id.
5. **Test** the point in `CapabilityContributionsApiTest` (it shows while live, goes when disabled, and returns),
   add a row to this page and to the manifest reference, and add a conformance scenario if a host draws it.
