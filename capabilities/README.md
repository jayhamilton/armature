# Capabilities

Each directory here is a service that plugs into Armature through a manifest, proving that adding a service
is a manifest and a small server, not a new portal ([ADR-0012](../docs/adr/0012-capability-manifests.md)).

**Boundary rule:** a capability may import only `contracts/`. It never imports `backend/` or
`web/` code; it reaches Armature over MCP, A2A, or HTTP like any third party would.

**What a capability is:** a manifest following
[`contracts/capabilities/capability-manifest.v1.schema.json`](../contracts/capabilities/capability-manifest.v1.schema.json),
registered with `POST /capability` by a Capability Admin (INC-06a). Armature checks it whole, refuses one
written for another version of Armature, keeps its lifecycle (`INACTIVE`, `ACTIVE`, `FAILED`, `DISABLED`), and
offers what it contributes while it is working: gadget types, data sources, endpoints, and help (INC-06b).

## The demo's four capabilities (INC-06b)

| Folder | Contributes | Activates on |
| --- | --- | --- |
| [`hosting/`](hosting/manifest.json) | Endpoint `demo-hosting`, data source `site-speed`, gadget type `SiteHealthGadget`, help *Site health*; since INC-09a the events `site.slowed`, `site.recovered`, and `site.changed` from its hub; since INC-13c the skill `investigate-slowdown` | `onBoardOpen`, `onAsk:hosting` |
| [`traffic/`](traffic/manifest.json) | Endpoint `demo-traffic`, data source `visitors-by-day`, gadget type `VisitorTrendGadget`, help *Visitors by day* | `onAsk:traffic`, `onAsk:visitors` |
| [`servers/`](servers/manifest.json) | Endpoint `demo-servers`, data source `servers`, gadget type `ServerStatusGadget`, help *Server status* | `onAsk:servers`, `onAsk:scaling` |
| [`billing/`](billing/manifest.json) | Endpoint `demo-billing`, data source `billing-charges`, gadget type `ChargesGadget`, help *Charges by service* | `onAsk:bill`, `onAsk:billing`, `onAsk:charges` |

## A capability for another kind of person (INC-19a)

[`volunteers/`](volunteers/manifest.json) has nothing to do with the online store: a volunteer coordinator asks *Are we
covered for Saturday's food drive?* It adds the endpoint `demo-volunteers`, the data sources `drive-places`,
`volunteer-shifts`, and `drivers-to-ask`, a gadget type and a help page for each, and activates on `onAsk:volunteers`,
`onAsk:shifts`, and `onAsk:drive`. The guides site's landing page tells the same story with the same data.

## A service that sends events (INC-09a)

The Hosting service has a TMF hub at `/demo/hosting/hub`. Its manifest declares three events, each with a schema, the
endpoint whose data it changes, and that hub, so Armature subscribes there when it starts, with its listener as the
callback and a signing secret. When the demo scenario moves, the service sends `site.slowed` (the store's pages
became slow), `site.recovered` (fast again), or `site.changed` (anything else), signed; Armature checks the
signature and the schema, and the gadgets and pinned answers over the hosting data are refreshed. The store's other three
services have no hub, so the scenario still tells Armature about them from inside the process.

## A skill for the assistant (INC-13c)

The Hosting capability is `trusted` and teaches the assistant one skill,
[`investigate-slowdown`](hosting/skills/investigate-slowdown/SKILL.md): what to read, and in what order, when someone says the
site is slow. It reaches the assistant only for requests with one of the words its manifest lists.

## An MCP server in two lines (INC-07a)

[`status-map/`](status-map/manifest.json) is a short manifest: an id and the address of an MCP server. The server,
*Status map*, is a third party service written with the MCP SDK alone (it runs inside the demo backend at
`/demo/mcp/status-map`, as the REST services run under `/demo`). Armature reads its name, version, tools, and MCP
App from the server when it registers the folder, and skips it, with a line in the log, when the server cannot be
reached.

Its tools reach the assistant and data views (INC-07b), and its MCP App becomes the gadget type *Status map*
(INC-07c, INC-07d): the service's own view, shown in a sandboxed frame in either host with the tool's result as its
data. The folder leaves `trust` at `untrusted`, so the view only draws what it is given; a Capability Admin raises it
to `limited` (read only tools) or `trusted` (tools that change things, and links on allowed sites), as
[ADR-0030](../docs/adr/0030-mcp-app-trust-model.md) describes.

An MCP App should draw in the host's theme. Armature sends it as `hostContext.theme` (`light` or `dark`) in the answer
to `ui/initialize`, and again in `ui/notifications/host-context-changed` when the person changes theme. The Status map
view sets it on its root as `data-theme` and `color-scheme`, as the MCP Apps SDK's `applyDocumentTheme` does. A view
that stays light is drawn by the browser on a light backing of its own in a dark theme, so it shows as a light block
on the board, even on a gadget whose background is transparent.

## Another team's agent (INC-08d)

[`support-engineers/`](support-engineers/manifest.json) names an A2A agent by its card. The agent, *Support engineers*, is another
team's service written with the A2A SDK alone (it runs inside the demo backend at `/demo/a2a/support-engineers`). Its skill
`engineer-availability` becomes the data view *Support engineers* through `A2aSkillSource`: Armature sends the skill's input as
a data part and reads the engineers from the finished task's data artifact. While the demo's online store is slow,
the north engineer is busy with it. Activation reads the agent's card, and the capability is `FAILED` while it does not
answer.

Every capability also activates when one of its data sources is first read. The services themselves are the
backend's mock REST APIs under `/demo` (INC-04b), so the demo runs with one command; each manifest reaches them
through a relative endpoint address, exactly as it would reach a service of its own.

A folder keeps its help pages as markdown files beside `manifest.json`, each named by a `path`; the build
copies the folders to the backend's classpath, and the demo module registers them at startup with the pages
inlined, as a manifest sent over HTTP must carry them.
