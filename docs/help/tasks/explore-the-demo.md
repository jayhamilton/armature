---
title: Explore the demo
description: Sign in as a demo user, ask the demo question, and watch a board follow the demo services.
topic: task
---

# Explore the demo

A demo installation comes with five people, four mock services (Hosting, Traffic, Servers, Billing), a status map
app, and a support engineers agent, so you can try Armature end to end. The demo users are for a demo only.

| Sign in as | Password | Role |
| --- | --- | --- |
| alice@example.com | armature-demo | Org Admin, Default organization |
| bob@example.com | armature-demo | No role, Default organization |
| carol@globex.example | armature-demo | Org Admin, Globex organization |
| dave@example.com | armature-demo | Support Agent, Default organization |
| erin@example.com | armature-demo | Capability Admin |

## Steps

1. Open Armature and select **Sign in**. Sign in as Alice.
2. Select **Assistant** at the top of the screen and ask: *Why was my bill higher this month, and is it related to last
   week's slowdown?*
3. Read the answer, then select **Apply** on the board the assistant proposes. The board shows the charges, the
   site's speed, visitors by day, and the servers.

   [![The board the assistant made: charges by service, visitors by day, the site's speed, and the servers](../images/board.png)](../images/board.png)

4. Optionally, an administrator moves the demo services through their story (normal, slowdown, recovered, billed,
   credited). Boards and pinned answers that show those services update on their own.

## Result

You answered a question that needs four services from one screen, and have a board to come back to.

## Related topics

- [Armature at a glance](../concepts/armature-at-a-glance.md)
- [Ask the assistant](ask-the-assistant.md)
- [Roles and permissions](../concepts/roles-and-permissions.md)
