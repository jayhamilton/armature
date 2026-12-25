# INC-06c: Commands, menus with `when`, and settings

Spec: [`.work/specs/SPEC-INC-06.md`](../../.work/specs/SPEC-INC-06.md), the INC-06c section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/06c-commands`, from 06b
(PR #43).

## 1. Goal and vision link

A capability can now act, not only show: it places commands on gadget menus, visible only when what the
gadget shows calls for them, and carries them out in its own service. The plan's example is real: the Fiber
capability offers *Open a repair ticket* on the fiber gadget while the connection is down, and nowhere else.
A capability also has settings an administrator changes. Serves **consolidation** (acting on a service from
the board that shows it, not from its portal) and **no assumptions** (the server decides what is offered, as
links).

## 2. What was built

| Piece | Contents |
| --- | --- |
| `when` evaluation | `GadgetContext`: `gadget.type`, `gadget.componentType`, `gadget.capability`, `gadget.dataSource` (the data view, now named on contributed sources as `view`), `gadget.title`, `gadget.id`, `board.state`, `board.title`, and `data.<member>` from the gadget's data or its first row; `WhenClause` (06a) evaluates against it |
| Links | `GadgetDataLinks`, a port of the datasource module; the gadget data response carries one `arm:command` link per offered command (`href`, `name`, `title`), and its `ETag` covers the links too |
| Commands | `CapabilityCommands`: a command is offered when a live capability places it at `gadget/header`, its clause holds, and the person holds `board:edit` (decision 14). `POST /gadgetInstance/{id}/command/{command}` checks the same, activates the capability (`onCommand:`), fills the body's `${data.x}`, `${gadget.x}`, and `${config.x}` (`CommandTemplate`), and sends it through `EndpointClient` with the same address allow list and credentials as a read. Answers a `CommandResult` |
| Settings | `GET` and `PATCH /capability/{id}/configuration` (`capability:manage`): the declared properties in the dynamic form's shape with their values now, and `values` by key; a merge patch sets values or returns them to defaults, each checked against its setting (`CapabilitySettings`). Link `arm:configuration` |
| Problems | `command-not-offered` (409), `command-failed` (502), with help pages |
| Fiber 1.1.0 | `fiber.openTicket` on `gadget/header` when `gadget.capability == fiber && data.value == Down`, opening a TMF621 ticket that names the line and uses the setting `fiber.ticketSeverity` (dropdown: minor, major, critical; default major). The version rises so a deployment that kept 1.0.0 in PostgreSQL upgrades at startup |
| Docs | Relations `command` and `configuration`, the link relation and conformance tables, the Fiber help page |

## 3. Diagrams changed

Modules overview and module `capability` (its dependency on the datasource module's `EndpointClient`). The
sequence *capability activation*, which includes running a command, is 06e.

## 4. Decisions

Spec decisions 13 and 14 are carried out here. One addition: **contributed sources name their data view**
(`view`, beside `capability`), so a `when` clause can say *the gadget that shows fiber-connection*
(`gadget.dataSource`) whichever gadget type shows it. The plan's example keys on the gadget type; the demo's
*Customer services* board shows the fiber view in a built in statistic, so the clause keys on the capability.

**`EndpointClient`** now holds what `RestSource` did to reach an endpoint (the address, the allow list, the
credential), and both `RestSource` reads and commands write through it. A first try gave `RestSource` a write
method, and `DataSourceOpenClosedTest` refused it: nothing but the registry may depend on a strategy. The
refactor keeps that rule and gives reads and writes one place that decides where Armature may connect.

## 5. Evidence

- `RepairTicketTest` (real port, the demo's Fiber service over HTTP): the fiber gadget offers no command while
  the line is good (running it is `command-not-offered`), offers *Open a repair ticket* during the outage, and
  running it opens a ticket with severity `major`, then `critical` after Erin changes the setting; a capability
  whose service refuses its command is `command-failed`, and its command goes when it is disabled; Bob, a
  Viewer on the board, sees the outage but is offered no command and is refused one.
- `CapabilitySettingsApiTest`: settings are read in the form's shape, changed, and returned to defaults; values
  that do not fit are refused together; Alice gets neither the link nor the settings.
- `CommandTemplateTest`: placeholders in text, a whole placeholder keeping its type, a missing key empty.
- The backend suite passes locally except `ModuleDocumentationTest` (local JDK only, as in 06a); GitHub
  checks on the pull request.

## 6. Not done and why

- **The web**: the gadget header menu that shows `arm:command` links, and the settings page, are 06d and 06e.
  Until then the command runs over HTTP (the links are on every gadget's data).
- **Menu locations other than `gadget/header`** (board toolbar, assistant suggestions) are not offered: the
  validator refuses them, so a manifest cannot place a command where nothing would show it.
- **Device Management's reboot command** is not added: the mock service has no reboot to call.
- **A command's result does not refresh the board**: opening a ticket changes no data a gadget shows. A
  command that does change data reaches open boards when its service announces the change, as data changes
  always do (INC-04c).

## 7. Next part's entry criteria

06d (contributions in both web hosts) starts from this merge with every check green.
