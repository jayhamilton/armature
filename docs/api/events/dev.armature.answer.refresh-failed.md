# `dev.armature.answer.refresh-failed`

A pinned answer's refresh failed. The pinned answer is `FAILED`, keeps the value it had, and says why
in `failure`; it is tried again later, or when someone follows `arm:refresh`.

| | |
| --- | --- |
| Record | `PinnedAnswerRefreshFailed` (`backend/.../answer/PinnedAnswerRefreshFailed.java`) |
| Raised by | A refresh that cannot read the pinned gadget's data source (for example `data-source-unavailable`), or one that did not finish within `armature.answer.refresh-stuck-after` |
| Schema | [`contracts/events/dev.armature.answer.refresh-failed.v1.schema.json`](../../../contracts/events/dev.armature.answer.refresh-failed.v1.schema.json), version 1 |
| Subject | The pinned answer's id |
| Since | INC-05b |

## Example

```json
{
  "id": "9c8b7a6f-5e4d-4c3b-8a2f-1e0d9c8b7a6f",
  "time": "2026-12-22T15:09:00Z",
  "subject": "8e2c4b16-9a7d-4f3e-b1c0-5d6e7f8a9b0c",
  "organization": "default",
  "board": "4b8f0a52-71c2-4a9e-8d3f-0c6e5a1b2d34",
  "gadgetInstance": "c1d2e3f4-a5b6-4c7d-8e9f-0a1b2c3d4e5f",
  "problem": "data-source-unavailable"
}
```

## Who listens

Nobody in Armature yet.
