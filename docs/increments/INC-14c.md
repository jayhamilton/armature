# INC-14c: Your own services, ready for real use

Spec: [`.work/specs/SPEC-INC-14.md`](../../.work/specs/SPEC-INC-14.md). Branch: `inc/14c-ready-for-real-use`.

## 1. Goal and vision link

**Consolidation without a new monolith.** People could already put a service's data on a board. Now an organization can rely
on it: its endpoints and datasets last, are its own, and its administrator connects a service without asking whoever runs
Armature.

## 2. What was built

- **Endpoints, datasets, and approvals in PostgreSQL** (migration V18), on the `postgres` profile. Without it they stay in
  memory, as boards do.
- **Keys and passwords encrypted** with AES-256-GCM and a key from `ARMATURE_DATASOURCE_CREDENTIAL_KEY`. Without that key,
  Armature starts, but refuses to save a credential in the database.
- **Endpoints belong to an organization.** Another one neither sees them nor reads through them, which row level security
  enforces again in the database. Endpoints that come with a capability stay everyone's.
- **Hosts approved on screen.** While an administrator types an address, the Endpoints tab offers to approve its host. It is
  one element, `armature-approved-hosts`, in both hosts, on the new resource `/approvedHost`.
- **Private, loopback, and link local addresses are refused,** at approval and before every request.

## 3. Diagrams changed

`docs/architecture/c4/data-sources.puml`: `ReachableHosts` and the repositories.

## 4. Decisions

Decisions 15 to 21 in the spec, and [ADR-0036](../adr/0036-bring-your-own-services.md). Two change who can do what:

- **An Org Admin may now define endpoints.** The penetration test had an Org Admin refused, because an endpoint was then
  every organization's. That test now checks that one organization's administrator cannot change another's.
- **A saved key is no longer reused for another service.** Before, whoever could change an endpoint could point it at a
  server of their own and be sent the key.

## 5. Evidence

- **With a real backend and a real public API, in both hosts:** an Org Admin was refused a name that points at a private
  address, approved `jsonplaceholder.typicode.com`, tested it, and saved the endpoint, using only the screen. Another
  organization's administrator saw neither.
- **The backend suite,** in which `ApprovedHostApiTest` has a name move to a private address after its approval, and
  `EndpointApiTest` has another organization try to list, change, and read through an endpoint.
- **The PostgreSQL tests** run only where Docker is, so on GitHub: the same contract for both kinds of storage, no readable
  credential in the table, and row level security on the three new tables.
- `settings-and-forms.spec.ts` in both hosts, and `sign-in.e2e.spec.ts` with a real backend.

## 6. Not done and why

- **Changing the encryption key** means entering each credential again. The spec asks for no rotation.
- **A very small gap in the address check** remains while a name's answer expires; ADR-0036 describes it.
- **The operator's list is still the only one for MCP servers, A2A agents, and hub callbacks.** They are the platform's.
- **Changes to endpoints are not in the audit trail one by one,** as before; approvals of hosts are.
- Counts still cover only what the service answers, one page of a paged list (14b).

## 7. Next part's entry criteria

INC-14 is complete. What comes next needs the owner's decision.
