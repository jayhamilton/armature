# `dev.armature.board.locked`

A published board was locked. Its details, rows, and gadgets refuse changes with `board-read-only` until it is unlocked.

| | |
| --- | --- |
| Record | `BoardLocked` (`backend/.../board/BoardLocked.java`) |
| Raised by | `POST /board/{id}/lock` (link `arm:lock`), from `PUBLISHED` to `LOCKED` |
| Schema | [`contracts/events/dev.armature.board.locked.v1.schema.json`](../../../contracts/events/dev.armature.board.locked.v1.schema.json), version 1 |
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
  "to": "LOCKED",
  "boardVersion": 6
}
```

## Who listens

Nobody in Armature yet. The first listeners arrive with pinned answers (INC-05) and the `/hub`
subscription resource (INC-09).
