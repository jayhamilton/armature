# 30. MCP Apps run in a sandbox whose limits the capability's trust level sets

## Status

Accepted (SPEC-INC-07, decisions 3 and 8, taken under ADR-0025 on 2026-12-25).

## Context and Problem Statement

INC-07 lets a capability contribute a gadget drawn by its own MCP App: HTML and script written by the service,
fetched from its MCP server, and run inside a board next to everyone else's gadgets. Until now Armature showed only
apps from its own backend, in one sandboxed iframe, and the code said to revisit that "before pointing this at a
server Armature does not control". A third party view could read the board around it, reach the network, open
windows, call the service's tools that change things, or ask the assistant to act, unless something stops it. How
far may a contributed view reach, who decides, and what enforces it?

## Decision Drivers

- A two line manifest must be safe by default: registering a server must not open the dashboard to its code.
- The administrator who registers a capability is the one who can judge how far its service is trusted.
- Every limit must hold even if the host code is wrong in one place: the server decides what a tool call may do.
- Hosts must stay simple enough that React and Angular enforce the same rules from the same core code.

## Considered Options

1. The reference double iframe (a sandbox proxy on its own origin), with every view given the same rights.
2. One sandboxed iframe for every view, with rights chosen by a trust level in the manifest, enforced on the server
   for tool calls and in core for messages, and a content security policy written by the server.
3. No contributed views: only Armature's own elements draw gadgets.

## Decision Outcome

Option 2.

- **Sandbox.** The view's HTML goes into an iframe through `srcdoc` with `sandbox="allow-scripts"` only: an opaque
  origin (no cookies, storage, or access to the board's page), no popups, no top navigation, no forms.
- **Content security policy.** The server puts a policy first in the view's HTML, before anything the view wrote:
  `default-src 'none'`, inline script and style, `data:` and `blob:` media from the view itself, and nothing else
  except the allowed origins.
- **Origin allowlist.** A view may reach only the origins both its resource declares (`_meta.ui.csp`) and the
  manifest grants (`app.origins`), and none at all when the capability is `untrusted`.
- **Trust levels**, declared in the manifest's `trust` and shown on the Capabilities tab:

  | Level | The view may | Network |
  | --- | --- | --- |
  | `untrusted` (default) | draw its tool result, resize, log | none |
  | `limited` | also call its own server's read only tools that the manifest's filter includes | the allowlist |
  | `trusted` | also call included tools that change things (for people who may edit the board) and open https links | the allowlist |

- **Message validation.** The host passes on only JSON-RPC 2.0 messages from the view's own window, below a size
  limit, whose method is in the app's `allowedMethods`; anything else is answered with an error or dropped. No level
  lets a view message the assistant (`ui/message`) or change its context.
- **Server enforcement.** A view's tool calls go through `POST /gadgetInstance/{id}/app/tool`, which checks the trust
  level, the tool's server, the manifest's filter, read only annotations, and `board:edit` again, whatever the host
  allowed. A tool that does not say it only reads counts as one that changes things.

### Consequences

- Good: a server registered with two lines gets a view that can only draw; anything more is an administrator's
  written choice in the manifest.
- Good: the same rules in both hosts, from core, and the server as the last word on what a tool call does.
- Bad: a view cannot keep state between loads (no storage on an opaque origin) or use a real origin's features; a
  service that needs them must be `trusted` and still will not get them. The double iframe can be added later if a
  level ever needs a real origin.
- Bad: one sandboxed frame relies on the browser's sandbox and policy enforcement being right; that is the same
  trust every MCP Apps host places in the browser.

## More Information

SPEC-INC-07 (decisions 3 and 8), `CapabilityApps`, `docs/help/relations/app.md`, the MCP Apps extension
(SEP-1865), and Phase 5 of `backend/MODEL_INTEGRATION.md`.
