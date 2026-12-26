# Domain events

Facts in the past tense that Armature publishes when something has happened, so other modules, and
later other services, can react without the module that changed it knowing about them (plan, "Events
and pub/sub"). Every event is published in the same transaction as the change; on the `postgres`
profile, Spring Modulith's event publication registry records it for each listener that runs after
commit, which is the outbox Kafka will read from later.

| Type | Record | When |
| --- | --- | --- |
| [`dev.armature.board.published`](dev.armature.board.published.md) | `BoardPublished` | A draft board is published |
| [`dev.armature.board.discarded`](dev.armature.board.discarded.md) | `BoardDiscarded` | A draft board is discarded |
| [`dev.armature.board.locked`](dev.armature.board.locked.md) | `BoardLocked` | A published board is locked |
| [`dev.armature.board.unlocked`](dev.armature.board.unlocked.md) | `BoardUnlocked` | A locked board is unlocked |
| [`dev.armature.board.archived`](dev.armature.board.archived.md) | `BoardArchived` | A published board is archived |
| [`dev.armature.answer.pinned`](dev.armature.answer.pinned.md) | `AnswerPinned` | An answer is pinned to a board (INC-05b) |
| [`dev.armature.answer.refreshed`](dev.armature.answer.refreshed.md) | `PinnedAnswerRefreshed` | A pinned answer's refresh succeeds |
| [`dev.armature.answer.refresh-failed`](dev.armature.answer.refresh-failed.md) | `PinnedAnswerRefreshFailed` | A pinned answer's refresh fails |
| [`dev.armature.capability.event-received`](dev.armature.capability.event-received.md) | `CapabilityEventReceived` | A capability's service sent an event Armature took in (INC-09a) |

## Shape

Every board event carries the same fields; its JSON Schema in `contracts/events/` is the contract, and
`BoardEventContractTest` fails when the record and the schema disagree. Pinned answer events have the
same `id`, `time`, `subject` (the pinned answer's id), and `organization`, then fields of their own, and
`AnswerEventContractTest` checks them the same way.

| Field | Meaning | CloudEvents attribute |
| --- | --- | --- |
| `id` | The event's own UUID; a listener that sees it twice has seen it before | `id` |
| (the record's type) | Stable name, such as `dev.armature.board.locked` | `type` |
| `time` | When the change was saved | `time` |
| `subject` | The board's id, the future Kafka partition key | `subject` |
| `organization`, `actor`, `from`, `to`, `boardVersion` | Who changed what | `data` |
| (constant) | `/armature/board` | `source` |
| (the schema's `$id`) | The JSON Schema's address | `dataschema` |

No CloudEvents or Kafka library is used yet; this table is how the mapping will be done when Kafka is
adopted (plan, "Adding Kafka later"). Since INC-09b the same mapping is what `/hub` subscribers receive, in
CloudEvents structured JSON ([hub](../hub.md)); the [AsyncAPI document](../../../contracts/asyncapi/armature.asyncapi.yaml)
lists every event as a message.

## Rules

- **Additive only.** A field may be added; removing or changing one is a new type with a version
  suffix (`dev.armature.board.locked.v2`), never an edit in place.
- **Who and what, not the whole resource.** A listener that needs the board reads it (SPEC-INC-02,
  decision 7).
- **Listeners dedupe on `id`,** so a publication resubmitted after a restart does no harm.
