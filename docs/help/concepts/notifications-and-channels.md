---
title: Notifications and channels
description: How Armature tells you that something changed, the channels it can use, and what exists today.
topic: concept
---

# Notifications and channels

Armature can tell you when something you care about changes, on the channels you prefer: email, SMS, Microsoft Teams,
Slack, or inside Armature. You list your channels in the order to try them; the first that works delivers the notice,
and Armature itself always receives a copy, so a notice is never lost. A channel can be marked for urgent notices only.

Every notice links back to the live board, so a message is a way in, never a copy that goes stale.

## What sends a notice today

| Notice | When |
| --- | --- |
| A pinned answer changed | The service behind one of your pinned answers said its data changed, and the value is different |
| A digest | A board summary you scheduled (weekly or daily) is due, or you asked for it now |

## What exists today

- There is no screen yet for channels, notices, or digests. They are set through the API: see
  [Set your notification preferences](../tasks/set-notification-preferences.md) and
  [Schedule a board digest](../tasks/schedule-a-board-digest.md).
- No real email, SMS, Teams, or Slack account is connected yet. Each channel prepares the message exactly as it would
  send it and records it on the notice instead of sending it, so you can read what would have gone out.

## Related topics

- [Pinned answers](pinned-answers.md)
- [Glossary](glossary.md)
