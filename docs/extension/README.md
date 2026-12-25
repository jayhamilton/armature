# Extension guide

Adding a service to Armature should be a manifest, not a portal; this guide is how other teams do that
([ADR-0012](../adr/0012-capability-manifests.md), INC-06).

A **capability** is one JSON manifest that says where a service is, the data it offers, the gadgets that show
that data, the commands it carries out from a gadget's menu, its settings, and its help. An administrator
registers it (the Capabilities page, or `POST /capability`), and from then on Armature activates it when it is
needed, shows what it contributes in every host, and takes it all away again when it is disabled or removed. No
Armature code changes, and no host knows the capability by name.

| Page | What it holds |
| --- | --- |
| [Manifest reference](manifest-reference.md) | Every member of a version 1 manifest, the activation events, the `when` clause language, and what registration checks |
| [Contribution points](contribution-points.md) | What each point adds, where it shows, the port that carries it, and how to add a new point |
| [Capability activation](../architecture/sequences/capability-activation.svg) | Registration, activation on first use, a contributed gadget's data, and a command from its menu, end to end |

## A first capability

1. **Start from an example.** Copy [`contracts/capabilities/examples/weather.json`](../../contracts/capabilities/examples/weather.json),
   or one of the demo folders under [`capabilities/`](../../capabilities), and give it your own `id`.
2. **Point it at your service**: an endpoint with your service's address (on `armature.datasource.allowed-hosts`
   if it is outside Armature) and, if the service has one, a `health` path.
3. **Offer data**: a data source that reads a path and maps its answer, with a description the assistant can
   choose by.
4. **Give it a gadget and help**: a gadget type on a built in element, using that data source, with a help page.
5. **Register it** as Erin (the demo's capability administrator) on the Capabilities page, or with
   [`backend/http/capabilities.http`](../../backend/http/capabilities.http). A refusal lists every problem with where it is. Activate it, open the library, and add
   your gadget.
6. **Add a command** once the read side works: a request to your service, placed on `gadget/header` with a `when`
   clause, and any settings it needs.

The `armature-create-capability` skill walks an assistant through the same steps, and `armature-add-gadget`
covers a new element when no built in one can draw your data.
