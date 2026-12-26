# `dev.armature.answer.refreshed`

A pinned answer was refreshed: its gadget's data source answered, and the pinned answer is `FRESH` with
the value it read. `changed` says whether the value is different from the one before, and `cause` (since INC-09c,
an added field) why it was refreshed: `pushed` (its data source pushed a change), `due` (it was old or marked stale),
or `asked` (`arm:refresh`).

| | |
| --- | --- |
| Record | `PinnedAnswerRefreshed` (`backend/.../answer/PinnedAnswerRefreshed.java`) |
| Raised by | A refresh that succeeds: after a pushed change that covers the answer's data, when the value is older than `armature.answer.refresh-after`, or `POST /pinnedAnswer/{id}/refresh` (link `arm:refresh`) |
| Schema | [`contracts/events/dev.armature.answer.refreshed.v1.schema.json`](../../../contracts/events/dev.armature.answer.refreshed.v1.schema.json), version 1 |
| Subject | The pinned answer's id |
| Since | INC-05b |

## Example

```json
{
  "id": "5a6b7c8d-9e0f-4a1b-8c2d-3e4f5a6b7c8d",
  "time": "2026-12-22T15:09:00Z",
  "subject": "8e2c4b16-9a7d-4f3e-b1c0-5d6e7f8a9b0c",
  "organization": "default",
  "board": "4b8f0a52-71c2-4a9e-8d3f-0c6e5a1b2d34",
  "gadgetInstance": "c1d2e3f4-a5b6-4c7d-8e9f-0a1b2c3d4e5f",
  "changed": true,
  "cause": "pushed"
}
```

## Who listens

Since INC-09c, channels: a refresh with `cause` `pushed` that changed the value notifies the person who pinned the
answer on their preferred channel. Since INC-09b, `/hub` subscribers who pinned it. When the value changed, the refresh also tells the board's open clients
through `gadget.data.changed` on the event stream, so they redraw the gadget.
