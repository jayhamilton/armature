# Link relations

Every board, gadget instance, gadget's data, dataset, board composition, answer, pinned answer, and capability carries plain HAL `_links` ([ADR-0004](../adr/0004-plain-hal-state-gated-links.md),
[ADR-0028](../adr/0028-links-assembled-in-house.md)). A link is present only when the resource's
lifecycle allows the action **and** `AccessPolicy` permits the caller, the same two checks the API
makes before it acts, so a client shows an action because its link is there and never decides from
roles itself.

HAL links carry only `href` and `title`, so what following a relation means (its method and body) is
written once, here and on each relation's page. The `arm` CURIE points every relation at its page in
the user guide: `https://jayhamilton.github.io/armature/relations/{rel}`, built from
[`docs/help/relations`](../help/relations).

| Relation | On | Present when | Request |
| --- | --- | --- | --- |
| `self` | board, gadget instance | always | `GET` |
| [`arm:configure`](../help/relations/configure.md) | board, gadget instance | board `DRAFT` or `PUBLISHED`, and `board:edit` | `PATCH`; a board's rows through `/board/{id}/row` |
| [`arm:remove`](../help/relations/remove.md) | board | `board:archive` | `DELETE` |
| | gadget instance | as `arm:configure` | `DELETE` |
| `arm:configure`, `arm:remove` | dataset | you made it, or `board:edit` in its organization | `PATCH`, `DELETE` |
| `arm:configure`, `arm:remove` | endpoint | `org:manage` or `capability:manage`, and it did not come with a capability | `PUT`, `DELETE` |
| `arm:remove` | approved host | `org:manage` or `capability:manage`, and it was approved on screen | `DELETE` |
| [`arm:data`](../help/relations/data.md) | gadget instance | the gadget has a data source (`properties.dataSource`) | `GET` |
| [`arm:share`](../help/relations/share.md) | board | `board:share` | `POST /roleAssignment` |
| [`arm:publish`](../help/relations/publish.md) | board | `DRAFT`, and `board:publish` | `POST`, no body, `If-Match` |
| [`arm:discard`](../help/relations/discard.md) | board | `DRAFT`, and `board:archive` | `POST`, no body, `If-Match` |
| [`arm:lock`](../help/relations/lock.md) | board | `PUBLISHED`, and `board:lock` | `POST`, no body, `If-Match` |
| [`arm:unlock`](../help/relations/unlock.md) | board | `LOCKED`, and `board:lock` | `POST`, no body, `If-Match` |
| [`arm:archive`](../help/relations/archive.md) | board | `PUBLISHED`, and `board:archive` | `POST`, no body, `If-Match` |
| [`arm:board`](../help/relations/board.md) | board composition | the board exists and the caller may read it | `GET` |
| [`arm:apply`](../help/relations/apply.md) | board composition | `PROPOSED`, and `board:edit` on the board (or a new board) | `POST`, no body |
| [`arm:reject`](../help/relations/reject.md) | board composition | `PROPOSED`, and `board:edit` on the board (or a new board) | `POST`, no body |
| [`arm:undo`](../help/relations/undo.md) | board composition | `APPLIED`, and `board:edit` on the board (`board:archive` for a new board) | `POST`, no body |
| [`arm:pin`](../help/relations/pin.md) | answer | the answer is the caller's and not pinned yet | `POST`, optional body `{ "board": { "id" } }` |
| [`arm:pinnedAnswer`](../help/relations/pinnedAnswer.md) | answer | the answer is pinned | `GET` |
| [`arm:answer`](../help/relations/answer.md) | pinned answer | always | `GET` |
| `arm:board` | pinned answer | the board exists and the caller may read it | `GET` |
| [`arm:gadgetInstance`](../help/relations/gadgetInstance.md) | pinned answer | the pinned gadget is still on its board | `GET` |
| [`arm:refresh`](../help/relations/refresh.md) | pinned answer | `FRESH`, `STALE`, or `FAILED` (no refresh running) | `POST`, no body |
| [`arm:send`](../help/relations/send.md) | digest | always, on your own digests (INC-09d) | `POST`, no body |
| [`arm:activate`](../help/relations/activate.md) | capability | `INACTIVE`, and `capability:manage` | `POST`, no body |
| [`arm:retry`](../help/relations/retry.md) | capability | `FAILED`, and `capability:manage` | `POST`, no body |
| [`arm:disable`](../help/relations/disable.md) | capability | `INACTIVE`, `ACTIVE`, or `FAILED`, and `capability:manage` | `POST`, no body |
| [`arm:enable`](../help/relations/enable.md) | capability | `DISABLED`, and `capability:manage` | `POST`, no body |
| [`arm:unregister`](../help/relations/unregister.md) | capability | not `ACTIVATING` or `ACTIVE`, and `capability:manage` | `DELETE` |
| [`arm:configuration`](../help/relations/configuration.md) | capability | it declares settings, and `capability:manage` | `GET`; `PATCH` with a JSON merge patch |
| [`arm:command`](../help/relations/command.md) | gadget data | a live capability places the command on the gadget's header, its `when` clause holds, and `board:edit`; one link per command, with `name` | `POST`, no body |
| [`arm:app`](../help/relations/app.md) | gadget data | the gadget is drawn by a capability's MCP App | `GET` |
| [`arm:app-tool`](../help/relations/app-tool.md) | MCP app | the capability is `limited` or `trusted` | `POST { name, arguments }` |

Problems use links too: `capability-already-registered` carries [`capability`](../help/relations/capability.md),
the capability already registered under that id, and `capability-unavailable` carries it while the capability is
registered.

Problems use links too: `board-read-only` and `transition-not-allowed` carry `current` (the board)
and the transitions the caller may take instead, such as `arm:unlock`. `composition-out-of-date`
carries `current` (the board), `composition`, and the composition's transitions still open, such as
`arm:reject`.

The rules live in `BoardLinks`, `BoardCompositionLinks`, `PinnedAnswerLinks`, and `CapabilityLinks` (links), and `BoardLifecycle` and
`BoardCompositionLifecycle` (transitions); `BoardLifecycleApiTest`
checks that each state offers exactly these links to the owner and none of the changing ones to a
Viewer. A new relation is a new `offer` in `BoardLinks`, a page in `docs/help/relations/`, and a row here.
