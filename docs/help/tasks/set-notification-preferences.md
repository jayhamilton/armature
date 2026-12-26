---
title: Set your notification preferences
description: Choose the channels Armature uses to reach you, in the order to try them.
topic: task
---

# Set your notification preferences

There is no screen for this yet; it is done through Armature's API while you are signed in.

## Steps

1. Read your current preference and the channels available:
   `GET /notificationPreference/me`.
2. Send your channels in the order to try them:

   ```http
   PUT /notificationPreference/me
   Content-Type: application/json

   { "channels": [
       { "channel": "teams", "address": "https://example.webhook.office.com/..." },
       { "channel": "sms", "address": "+12015550123", "urgentOnly": true },
       { "channel": "email", "address": "alice@example.com" } ] }
   ```

   A channel is `email`, `sms`, `teams`, or `slack`. Mark one `urgentOnly` to use it for urgent notices only. You
   always receive a copy in Armature itself.
3. To see what was sent to you: `GET /notification`, newest first.

## Related topics

- [Notifications and channels](../concepts/notifications-and-channels.md)
- [Schedule a board digest](schedule-a-board-digest.md)
