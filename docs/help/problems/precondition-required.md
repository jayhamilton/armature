---
type: https://jayhamilton.github.io/armature/problems/precondition-required
title: This change needs the version you last saw
status: 428
code: ARM-REQ-428-PRECONDITION-REQUIRED
---

# This change needs the version you last saw

## What happened

A `PATCH` was sent without an `If-Match` header, so it was refused and nothing was changed.

## Why

Armature only applies a partial change when it knows which copy of the resource the change was made from. Without that, a change made from an old copy could silently overwrite a newer one. Boards, rows, and gadget instances therefore require `If-Match` on `PATCH`.

## What you can do

- Read the resource first and keep the `ETag` header from the response.
- Send that value back in `If-Match`, for example `If-Match: "5"`.
- If you get `board-version-conflict` instead, the board changed in between: read it again and retry with the new `ETag`.

## For the assistant

Read the resource, then send the same change again with its `ETag` in `If-Match`. This is safe to retry once, because nothing was changed.
