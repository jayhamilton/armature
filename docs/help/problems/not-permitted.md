---
type: https://jayhamilton.github.io/armature/problems/not-permitted
title: You may not do this
status: 403
code: ARM-AUTH-403-NOT-PERMITTED
---

# You may not do this

## What happened

You are signed in and may see this resource, but your roles do not allow the change you asked for. Nothing was changed. The detail names the permission that was missing, for example `board:edit`.

## Why

Each person holds roles: Owner, Editor, or Viewer on a board, or Org Admin or Support Agent in their organization. Each role grants some permissions, and every change needs one. A Support Agent, for example, may read every board in the organization but change none of them. The full table is in the permissions matrix of the security documentation.

The same problem is returned when a signed in browser session sends a change without its CSRF token. Then the detail says so.

## What you can do

- Ask the board's owner, or an admin of your organization, for a role that grants the permission named in the detail. They can share the board with you as an Editor or an Owner.
- If the detail mentions the CSRF token, send the value of the `XSRF-TOKEN` cookie in the `X-XSRF-TOKEN` header, or use a bearer token instead of the browser session.

## For the assistant

Do not retry: the answer will be the same until someone changes the person's roles. Tell the person which permission they lack, in plain words, and who can grant it. Never guess which roles they hold.
