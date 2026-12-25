# INC-06d: Capability contributions in both web hosts

Spec: [`.work/specs/SPEC-INC-06.md`](../../.work/specs/SPEC-INC-06.md), the INC-06d section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/06d-web`, from the 06c merge
(PR #44).

## 1. Goal and vision link

What a capability contributes on the server now shows in the browser, the same way in React and Angular: its
gadget types join the library, a gadget's header offers the commands its data links to, and its help comes
from the server. Nothing in either host names a capability; each reads what the server offers and draws it.
Serves **multi framework UI** (the behavior is written once in `@armature/core`) and **no assumptions** (the
menu is the gadget's `arm:command` links, nothing more).

## 2. What was built

| Piece | Contents |
| --- | --- |
| Core | `capability/capability.ts`: `CapabilityClient` (`gadgetTypes`, `contributedTypes`, `run` through an `arm:command` link, `help` for a contributed page, and for administrators `list`, `register`, `follow` a lifecycle link, `unregister`, `configuration`, `configure` with a merge patch); `commandsOf` reads a resource's commands from its links; `commandOutcome` is the one line every host shows after running one; `lifecycleSteps`, `canUnregister`, `canConfigure`. `GadgetDataResource` carries `_links`; `HostSync.capabilities()` gives a host the client with its session |
| Library | Both hosts add the contributed types to the built in library while signed in, keyed by the type's own name, and read them again when the panel opens and when the person signs in or out, so a type goes when its capability goes |
| Gadget header | A *Commands* button and menu, shown only while the gadget's data offers commands; running one shows how it went under the header (`role="status"`) |
| Help | A contributed type's `helpTopic` (`capabilities/<capability>-<page>`) is read from the server; built in topics still come from the host's own assets |
| Gadgets | A contributed gadget keeps its `type`, `capability`, and `helpTopic` on the server under `properties.gadget`, and its data source under `properties.dataSource`, through the existing mapping in `host-boards.ts` |
| Dev proxies | `/gadgetType`, `/capability`, and `/help/capabilities/` reach the backend from both dev servers |
| Conformance | *A capability's contributions come and go* (`tests/capabilities.spec.ts`), with `support/capability-stub.ts`; `DataStub` can now send links |

## 3. Diagrams changed

None. The web hosts have no diagrams of their own yet; the sequence *capability activation* (06e) covers the
browser's part.

## 4. Decisions

No new spec decisions. Two choices of detail:

- **The library reads contributions again each time it opens**, not on a timer or a server event. The panel is
  where a person would notice a type, and the server's list is cheap. A capability that goes while the panel is
  open shows the change at the next opening.
- **The command's outcome is a line under the header**, not a toast, so it stays with the gadget it is about
  and both hosts draw it with what they already have.

The conformance scenario found one thing the builds did not: the Angular host is zoneless, so a data read or a
command's answer that ends in a promise changes the gadget's commands without Angular drawing them. The element
gadget and the header now mark their view for checking when either arrives.

## 5. Evidence

- `capability.test.ts` (core, node:test): commands from links and none without them, only contributed types
  kept, a command run with the CSRF header, a refusal read as a problem and described, help as markdown and
  nothing once gone, lifecycle steps from links only, a lifecycle link followed, settings changed with
  `application/merge-patch+json`.
- Both hosts build (`tsc -b && vite build`, `ng build`) and the core suite passes locally (140 tests).
- The conformance scenario type checks here. It runs in both hosts, on Linux and Windows, in CI on the pull
  request, and so do the Angular unit tests: this workspace has no browser to run either.

## 6. Not done and why

- **The Capabilities page** (the list, lifecycle buttons, registering a manifest, settings in the dynamic form)
  is 06e; the client it needs is here.
- **The library does not group contributed types by capability**; each card carries `data-capability` for a
  later filter, and the title says what it is.
- **A command that changes data** reaches the board through its service's change announcement (INC-04c), as
  06c noted; the header does not read the data again on its own.

## 7. Next part's entry criteria

06e (the Capabilities page, the extension docs, and the skills) starts from this merge with every check green.
