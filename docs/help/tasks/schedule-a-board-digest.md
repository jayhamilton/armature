---
title: Schedule a board digest
description: Get a summary of a board every week or every day, on the channels you choose.
topic: task
---

# Schedule a board digest

There is no screen for this yet; it is done through Armature's API while you are signed in.

## Steps

1. Create the digest for a board you may read:

   ```http
   POST /digest
   Content-Type: application/json

   { "board": "<the board's id>",
     "schedule": { "every": "week", "day": "MONDAY", "time": "08:00", "zone": "America/New_York" },
     "channels": ["email"] }
   ```

   Use `"every": "day"` for a daily digest (no `day`). Leave out `channels` to use your notification preference.
2. To send it now: `POST /digest/<id>/send`.
3. To list your digests: `GET /digest`. To stop one: `DELETE /digest/<id>`.

## Related topics

- [Notifications and channels](../concepts/notifications-and-channels.md)
- [Set your notification preferences](set-notification-preferences.md)
