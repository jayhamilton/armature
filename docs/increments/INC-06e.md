# INC-06e: The Capabilities tab, the extension guide, and two skills

Spec: [`.work/specs/SPEC-INC-06.md`](../../.work/specs/SPEC-INC-06.md), the INC-06e section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/06e-capabilities-page`, from 06d
(PR #45).

## 1. Goal and vision link

The last part of INC-06 makes capabilities something a person manages and another team can write. An
administrator sees every capability, takes the lifecycle steps its links offer, changes its settings, and
registers a new manifest, in either host. Another team reads one guide, the manifest reference, and the
contribution point catalog, or asks an assistant with the `armature-create-capability` skill. Serves **adding a
service is a manifest, not a portal** and **multi framework UI**.

## 2. What was built

| Piece | Contents |
| --- | --- |
| Capabilities tab | Configuration, Capabilities in both hosts: each capability with its id, version, publisher, state (and why, when `FAILED`), and what it adds; one button per lifecycle link (*Activate*, *Retry*, *Disable*, *Enable*, with the link's title as a tooltip), *Settings* when it offers `arm:configuration`, and *Remove* when it offers `arm:unregister`; settings in the existing dynamic form, saved as a merge patch of what changed; a *Register* form taking a manifest. Refusals show in the hosts' error presenter, with every field problem and its pointer |
| Core | `lifecycleSteps` gains a button label; `contributionSummary` (*1 gadget type, 1 command*); `settingsChanges` (only the changed settings, each as its type); `CapabilityConfiguration` |
| Extension guide | [`docs/extension/README.md`](../extension/README.md) (what a capability is, and a first capability in six steps), [`manifest-reference.md`](../extension/manifest-reference.md) (every member, activation events, `when` clauses and their keys, what registration checks), [`contribution-points.md`](../extension/contribution-points.md) (each point, where it shows, its port, and how to add a point) |
| Sequence | *Capability activation*: Erin registers Fiber, Alice adds its gadget, the first read activates it, its data links to *Open a repair ticket*, running it opens a ticket, and disabling Fiber takes it all away |
| Skills | `armature-create-capability` (a manifest folder, help pages, and proof in a local Armature) and `armature-add-gadget` (a contributed type, or a new element with its library entry and help) |
| Conformance | *The Capabilities tab offers what each capability's links allow and registers a manifest*, in both hosts |

## 3. Diagrams changed

New sequence *capability activation*; the sequences index lists it.

## 4. Decisions

Spec decision 16: **the Capabilities page is a tab of the Configuration dialog**, not a page in the sidenav.
The hosts route only home and login, the dialog is where endpoints (which capabilities now contribute) are
already managed, and the Angular dev proxy matches by prefix, so a `/capabilities` route would have gone to the
backend.

**Settings save as you change them**, as a gadget's properties do in the same form, sending only what changed.
A value the setting refuses comes back as a problem at once, beside the field that caused it.

## 5. Evidence

- Core tests (node:test, 142 passing): the summary, button labels from links only, and settings patches with
  number coercion and untouched keys left out.
- Both hosts build. The new conformance scenario and the Angular unit tests run in CI on the pull request in
  both hosts, on Linux and Windows; this workspace has no browser.
- The manifest reference was written from the schema and checked against `ManifestValidator`,
  `CapabilityRegistry.conflicts`, and `GadgetContext`; the sequence renders and `check-svg.sh` passes.

## 6. Not done and why

- **The Register button shows to everyone signed in.** The capability collection offers no link that says who
  may register, so a person without `capability:manage` sees the button and gets `not-permitted`. A link on the
  collection would fix this; it belongs with the HAL client work.
- **Upgrading a capability from the tab** (`PUT /capability/{id}/manifest`) is not offered; registering a higher
  version of a folder capability happens at startup, and over HTTP the walkthrough shows it.
- **The skills were written, not run** against a new team's service: the demo capabilities follow the same
  steps, and the first outside capability will test them.

## 7. INC-06 summary

A service now joins Armature as a manifest. Registering one adds its endpoint, data views, gadget types, a
command on the right gadgets at the right time, settings, and help, in both hosts and to the assistant, with no
Armature release; disabling it takes all of that away, and a gadget left behind says why it is empty.

| Part | PR | What it added |
| --- | --- | --- |
| 06a | #42 | The manifest schema and `ManifestValidator` (every problem at once, with pointers); semantic versions and ranges; the `when` clause interpreter; the capability lifecycle (`REGISTERED`, `INACTIVE`, `ACTIVATING`, `ACTIVE`, `FAILED`, `DISABLED`) with its state diagram; the registry in memory and in PostgreSQL; `/capability` with lifecycle links; three problems; Erin, the capability administrator |
| 06b | #43 | Contribution ports in the modules that own each place (data views, gadget types, help, endpoints); activation on events, on first use, and through dependencies and health; `capability-unavailable`; `GET /gadgetType`; the four demo services repackaged as capabilities |
| 06c | #44 | Commands, `gadget/header` menus with server side `when` clauses offered as `arm:command` links, and settings; `EndpointClient`, so reads and commands reach services through one allow list; Fiber's repair ticket |
| 06d | #45 | `@armature/core`'s `CapabilityClient`; contributed types in both libraries, the gadget header's command menu, and contributed help in both hosts; conformance *a capability's contributions come and go* |
| 06e | this | The Capabilities tab in both hosts; the extension guide, manifest reference, and contribution point catalog; sequence *capability activation*; skills `armature-create-capability` and `armature-add-gadget` |

**The plan's measure:** "Registering the Fiber capability adds its connection health gadget, its repair ticket
menu item on degraded connections, and its help, with no Armature release; disabling it removes them cleanly."
It holds and is tested at both ends: `CapabilityContributionsApiTest` and `RepairTicketTest` on the server
(the type, data view, and help arrive and go with the capability, and the repair ticket is offered only during
the outage, only to people who may edit the board), and the conformance scenarios in both hosts (the type joins
and leaves the library, the menu runs the command, help comes from the server, and the tab disables and
registers).

**Try it:** run the backend and a host, and sign in as `alice@example.com`. Add *Connection health* from the
library, then `curl -X POST http://localhost:8080/demo/scenario/outage`: the gadget shows Down and its header
offers *Open a repair ticket*. Sign in as `erin@example.com`, open Configuration, Capabilities, change Fiber's
ticket severity, or disable Fiber and watch the type leave the library.

**Measurements not run:** whether the assistant chooses contributed data views as well as built in ones needs a
model, which the owner asked on 2026-12-21 not to need for now.

**Open limits:** commands show only in the gadget header (the one menu location in version 1); the Register
button is not link gated (above); `onCustomerService` activation waits for a way to know a customer's services.

## 8. Next increment's entry criteria

INC-07 (MCP capabilities and MCP Apps as gadgets) starts from this merge with every check green. The manifest
grows its first non HTTP source there, and the contribution point catalog says how a new point is added.
