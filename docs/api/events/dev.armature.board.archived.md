# `dev.armature.board.archived`

A published board was archived. It can no longer change or move to another state.

| | |
| --- | --- |
| Record | `BoardArchived` (`backend/.../board/BoardArchived.java`) |
| Raised by | `POST /board/{id}/archive` (link `arm:archive`), from `PUBLISHED` to `ARCHIVED` |
| Schema | [`contracts/events/dev.armature.board.archived.v1.schema.json`](../../../contracts/events/dev.armature.board.archived.v1.schema.json), version 1 |
| Subject | The board's id |
| Since | INC-02b |

## Example

```json
{
  "id": "6f1c1d1e-3c55-4a5e-9a0e-2b7c8d9e0f11",
  "time": "2026-12-20T15:04:05Z",
  "subject": "4b8f0a52-71c2-4a9e-8d3f-0c6e5a1b2d34",
  "organization": "default",
  "actor": "alice",
  "from": "PUBLISHED",
  "to": "ARCHIVED",
  "boardVersion": 6
}
```

## Who listens

Nobody in Armature yet. The first listeners arrive with pinned answers (INC-05) and the `/hub`
subscription resource (INC-09).
