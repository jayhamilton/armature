# INC-02a: Board transitions and links

Spec: [`.work/specs/SPEC-INC-02.md`](../../.work/specs/SPEC-INC-02.md), the INC-02a section, with
decisions 1 to 6 taken under [ADR-0025](../adr/0025-increments-proceed-without-approval.md).
Branch: `inc/02a-board-transitions-and-links`, from `main` at `c92f253` (INC-01d5 merged, PR #22).

## 1. Goal and vision link

Make the board lifecycle real on the API and let each response say what the reader may do next. A
board moves between `DRAFT`, `PUBLISHED`, `LOCKED`, and `ARCHIVED` through named transitions, and
every board and gadget instance carries links for exactly the actions its reader may take now. Serves
**Hypermedia drives the UI** and **No assumptions**: a client, person or agent, learns what it can do
from the response, not from rules copied into the client.

## 2. What was built

| Piece | Contents |
| --- | --- |
| Transitions | `POST /board/{id}/publish`, `/discard`, `/lock`, `/unlock`, `/archive`. Each requires `If-Match`, answers `200` with the board and its new `ETag`, and is checked by `@PreAuthorize` against the permission `BoardEvent` names for it |
| Read only states | `BoardState.editable()`; `LOCKED` and `ARCHIVED` refuse any change to details, rows, or gadget instances with the new problem `409 board-read-only`, which links to the board and to the transitions that would make it editable |
| Refused transitions | `409 transition-not-allowed` now says which state refused which event ("A LOCKED board cannot publish.") and links to the transitions the board does allow |
| Links | `BoardLinks` writes HAL `_links` on every board and gadget instance: `self`, a `curies` entry for `arm`, then `arm:configure`, `arm:remove`, `arm:share`, and the transitions, each only when the state and `AccessPolicy` allow it (ADR-0028) |
| Relation pages | One user guide page per `arm:` relation under `docs/help/relations`, which the CURIE's `href` resolves to, and `docs/api/link-relations.md` listing them |
| Walkthrough | `backend/http/board-resources.http` publishes, locks, is refused a change, and unlocks a board; `HttpFileTest` runs it |

## 3. Diagrams changed

- New [board lifecycle](../architecture/state/board-lifecycle.svg), written by
  `BoardLifecycleDiagramTest` from `BoardLifecycle`, so it cannot drift from the code (ADR-0013).
- New sequence [lock a board](../architecture/sequences/lock-a-board.svg): following `arm:lock`,
  a refused change, and `arm:unlock`.

## 4. Decisions

Decisions 1 to 6 in the spec. The ones a reader will notice: transitions are `POST` sub resources,
not a `PATCH` of `state`; links are built in house rather than with Spring HATEOAS (new
[ADR-0028](../adr/0028-links-assembled-in-house.md)); `arm:share` depends on the permission only, so
sharing keeps working in every state as it did in INC-01c3; responses stay `application/json`.

## 5. Evidence

- `BoardLifecycleApiTest` (5): a draft board's links for its owner; a locked board refusing a change
  with `board-read-only` and its remedies; gadget instance links; a refused transition with remedies,
  `428` without `If-Match`, and `412` with a stale one; a Viewer seeing only `self` and getting `403`
  on a transition.
- `BoardLifecycleDiagramTest`, `ProblemCatalogTest` (the new problem has its page),
  `PatternCatalogTest` (`BoardLinks` is a Builder), `HttpFileTest` (the walkthrough).
- Full backend suite: 254 tests, all passing. The user guide builds with the relation pages and
  reports "Every problem type has its page (15)". `check-svg.sh`: all 30 diagrams up to date.
- GitHub checks: on the pull request.

## 6. Not done and why

- **Domain events for each transition:** INC-02b.
- **The hosts reading links** (lock, publish, remove, and configure shown only when offered), queued
  transitions in the sync engine, the board editing machine, and the `armature-add-lifecycle` skill:
  INC-02c. Until then the hosts ignore `_links` and do not offer transitions.
- **`application/hal+json` by content negotiation:** when a client asks for it (decision 6).

## 7. Next increment's entry criteria

INC-02b starts from this merge: every transition goes through `BoardService.transition`, the one
place that will publish its event.

Size: about 1,020 changed lines (Java and tests about 520, docs, relation pages, and diagrams
about 400, spec and this report about 100), under the 1,500 guideline.
