---
title: Roles and permissions
description: Who may read, edit, publish, share, and manage what in Armature.
topic: concept
---

# Roles and permissions

What you can do on a board depends on your role on that board or in your organization. Armature shows a button only
when you may use it, so the screen already reflects your role.

| Role | Holds it on | May |
| --- | --- | --- |
| Viewer | One board | Read it |
| Editor | One board | Read and change it, ask the assistant to change it, pin answers to it |
| Owner | One board (the person who created a board owns it) | Everything an Editor may, and publish, lock, share, and archive |
| Org Admin | The whole organization | Read, change, publish, lock, share, and archive every board in it; define endpoints and approve their hosts; read the audit trail; subscribe to events |
| Support Agent | The whole organization | Read every board in it; read the audit trail |
| Capability Admin | The platform | Register and manage capabilities; define endpoints for their own organization |

Some details matter in practice:

- An Org Admin may change boards they do not own, but does not ask the assistant to change them or pin answers to
  them. The board's Owner or an Editor does that.
- A board in another organization is not visible at all. Armature answers as if it did not exist.
- A board you can read but may not change in some way answers with [You may not do this](../problems/not-permitted.md). The owner can share the board with you as an Editor or Owner.

## Related topics

- [Share a board](../tasks/share-a-board.md)
- [Board states](board-states.md)
- [Sign in and out](../tasks/sign-in-and-out.md)
