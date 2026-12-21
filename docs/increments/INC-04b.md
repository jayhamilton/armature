# INC-04b: The four demo services

Spec: [`.work/specs/SPEC-INC-04.md`](../../.work/specs/SPEC-INC-04.md), the INC-04b section, with
decisions 6 and 7 taken under [ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch:
`inc/04b-demo-services`, from 04a (PR #33).

## 1. Goal and vision link

Stand up the customer's portfolio the plan's demo is built on: four systems that would each be a portal
today, and one board that reads all four. Serves **consolidation**: the board shows Fiber, 5G, Device
Management, and Billing side by side, each read through the same `RestSource` any outside system would
use, so the demo proves the seam rather than faking it.

## 2. What was built

| Piece | Contents |
| --- | --- |
| `demo` module | Four mock services under `/demo`, open without sign in, switched by `armature.demo.enabled` (default on, like the demo users) |
| Fiber | `/demo/fiber/service` (TMF638, connection health), `/demo/fiber/alarm` (TMF642, the outage), `POST /demo/fiber/troubleTicket` (TMF621) |
| 5G | `/demo/5g/service` (TMF638, the failover line), `/demo/5g/usage` (TMF635, one record a day) |
| Device Management | `/demo/devices/resource` (TMF639: two routers and an access point, firmware, connection, failover) |
| Billing | `/demo/billing/customerBill` and `/demo/billing/appliedCustomerBillingRate` (TMF678, charges by service) |
| Scenario | `DemoStep` `normal`, `outage`, `restored`, `billed`, `credited`; `POST /demo/scenario/{step}` moves it and publishes `ExternalDataChanged` for each service whose data changed |
| Endpoints | `demo-fiber`, `demo-5g`, `demo-devices`, `demo-billing`, with relative addresses, seeded at startup (`EndpointStore.put`, ids chosen by the caller) |
| Demo board | *Customer services* for Alice: fiber connection (statistic), 5G data usage (line chart), devices (table), charges by service (bar chart), each a `RestSource` shaped with `select` and `map`, `updateMode` `push`; its id comes from Alice's, so it is made once even in PostgreSQL |
| Events | `ExternalDataChanged` (data source module) for pushing sources; `DemoUserReady` (identity) so the demo module can set up content when the demo users exist |
| Walkthrough | `backend/http/demo-services.http` |

Every item has `id`, `href`, and `@type`, and its `href` reads it. No path carries a version
(ADR-0020), so the TMF `.../v4/...` prefixes are left out.

## 3. Diagrams changed

`module-demo` (new) and `components`.

## 4. Decisions

- **6:** the mock services run in the backend process, reached over HTTP through `RestSource`, so the
  demo runs with one command and nothing is faked inside the strategy.
- **7:** the demo board is Alice's, created when the identity module says the demo users are ready
  (`DemoUserReady`), as Alice (`ActingAs`), so her permissions apply.
- The scenario is a script, not a lifecycle: any step can be set at any time, so it is a plain enum
  rather than the State pattern boards use.

## 5. Evidence

- `DemoServicesTest` (5, real port so `RestSource` calls the services over HTTP): Alice's board reads all
  four services with the expected shapes; moving to `outage` changes what three gadgets read and
  publishes exactly the three changed services; `billed` adds the overage and reports Billing; every item
  of every collection is TMF shaped and its `href` reads it; a ticket opens, and one without a
  description is refused; an unknown step is refused.
- The full backend suite passes locally on Linux; `check-svg.sh` up to date.
- GitHub checks: on the pull request.

## 6. Not done and why

- **The board updating by itself** when the scenario moves: 04c turns `ExternalDataChanged` into
  `gadget.data.changed` on the event stream.
- **The web hosts showing the data:** 04d and 04e. Until then the hosts draw the demo board's gadgets with
  their sample data, and changing one of its gadgets in a host keeps only what the host knows, dropping
  the data source; 04d keeps it.
- **`demo-services.http` is not replayed by `HttpFileTest`,** which runs without a port; reading gadget
  data needs the backend to call itself. `DemoServicesTest` covers the same steps.

## 7. Next increment's entry criteria

04c (event stream) starts from this merge with every check green.
