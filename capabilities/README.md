# Capabilities

Each directory here will be a service (the demo's Fiber, 5G, Device Management, and Billing first) that
plugs into Armature through a manifest, proving that adding a service is a manifest and a small server,
not a new portal ([ADR-0012](../docs/adr/0012-capability-manifests.md)).

**Boundary rule:** a capability may import only `contracts/`. It never imports `backend/` or
`web/` code; it reaches Armature over MCP, A2A, or HTTP like any third party would.

**What a capability is (INC-06a):** a manifest following
[`contracts/capabilities/capability-manifest.v1.schema.json`](../contracts/capabilities/capability-manifest.v1.schema.json),
registered with `POST /capability` by a Capability Admin. Armature checks it whole, refuses one written for
another version of Armature, and keeps its lifecycle (`INACTIVE`, `ACTIVE`, `FAILED`, `DISABLED`). The four
demo services move here as manifests in INC-06b.
