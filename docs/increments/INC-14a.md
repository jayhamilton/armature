# INC-14a: Endpoints that can be trusted

Spec: [`.work/specs/SPEC-INC-14.md`](../../.work/specs/SPEC-INC-14.md). Branch: `inc/14a-trustworthy-endpoints`.

## 1. Goal and vision link

**Consolidation without a new monolith.** Armature lets people build a dashboard the way Jira does, with data that is not
Armature's. This part makes the first step dependable: connect a service from the screen, and believe what a gadget shows.

## 2. What was built

- **The Endpoints tab works with a real backend.** Both hosts called `/api/endpoints` at another address, without the
  session, and changes have needed one since INC-10c. So nobody could add an endpoint from the screen. The hosts now share
  core's `EndpointClient`, which sends the session and its token.
- **Test** reads an endpoint before it is saved (`POST /api/endpoints/test`), and shows the start of the answer, the time it
  took, and which gadgets can draw it as it is. A failure says why.
- **Listing endpoints needs a session.** The form shows only when the list offers `arm:create`.
- **Eight gadgets offer an endpoint,** not only the Bar Chart: every chart, the Table, the Number Card, and the Statistic.
- **No sample passes for data.** A gadget with a data source says that it is reading, why it could not, or that the answer
  does not fit. Before, a chart drew its built in sample rows in the last two cases. A source that fails later keeps its last
  values under "Not up to date".
- **A gadget follows the endpoint it was just given.** Before, it went on without it until the page was loaded again.
- **Open boards hear of a failure and of the recovery,** once each.

## 3. Diagrams changed

`docs/architecture/c4/data-sources.puml`: the Endpoints tab, `EndpointClient`, and `EndpointController`.

## 4. Decisions

Decisions 1 to 6 in the spec. No new ADR: nothing here changes the architecture.

## 5. Evidence

- **With a real backend, in both hosts:** `sign-in.e2e.spec.ts` has an administrator define and test an endpoint on screen,
  and another person put it on a board. It found that a gadget did not follow its new endpoint, which the stand in backend hid.
- **With a real public API, by hand, in both hosts:** a list of users from `jsonplaceholder.typicode.com` was tested, saved,
  and shown in a Table, using only the screen. When the endpoint was deleted, the open board said so.
- `EndpointApiTest`, `EventStreamTest`, `follow-gadget-data.test.ts`, `fit.test.ts`, and in both hosts `data.spec.ts` and
  `settings-and-forms.spec.ts`.

## 6. Not done and why

- **Most APIs still fit only a Table.** Charts need rows with a `name` and a `value`. Choosing fields by clicking is 14b.
- **Endpoints are lost at a restart, and shared by every organization.** Both are 14c. Until then an endpoint should not hold
  a key that matters.
- **Hosts are allowed in the environment,** `ARMATURE_DATASOURCE_ALLOWED_HOSTS`, not on screen (14c).
- **Another board that is already open** learns of a gadget's changed endpoint when it next syncs, as before.

## 7. Next part's entry criteria

14b (datasets) needs the owner's go ahead.
