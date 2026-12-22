# `dev.armature.answer.pinned`

An answer was pinned to a board: its gadget was put on the board, and a pinned answer keeps it current.

| | |
| --- | --- |
| Record | `AnswerPinned` (`backend/.../answer/AnswerPinned.java`) |
| Raised by | `POST /answer/{id}/pin` (link `arm:pin`); the pinned answer starts `FRESH` |
| Schema | [`contracts/events/dev.armature.answer.pinned.v1.schema.json`](../../../contracts/events/dev.armature.answer.pinned.v1.schema.json), version 1 |
| Subject | The pinned answer's id |
| Since | INC-05b |

## Example

```json
{
  "id": "0d7a3e52-5f0c-4f6e-9a61-3c2b1d0e9f87",
  "time": "2026-12-22T15:04:05Z",
  "subject": "8e2c4b16-9a7d-4f3e-b1c0-5d6e7f8a9b0c",
  "organization": "default",
  "actor": "alice",
  "answer": "2f9b7c1d-4e3a-4b5c-8d6e-0f1a2b3c4d5e",
  "board": "4b8f0a52-71c2-4a9e-8d3f-0c6e5a1b2d34",
  "gadgetInstance": "c1d2e3f4-a5b6-4c7d-8e9f-0a1b2c3d4e5f"
}
```

## Who listens

Nobody in Armature yet. Channels (INC-09) will tell people when an answer they pinned changes.
