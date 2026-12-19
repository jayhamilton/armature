---
type: https://jayhamilton.github.io/armature/problems/authentication-required
title: Sign in to use this resource
status: 401
code: ARM-AUTH-401-AUTHENTICATION-REQUIRED
---

# Sign in to use this resource

## What happened

The request reached a resource that belongs to an organization, such as a board, without saying who is calling, or with a token that was refused. Nothing was read or changed.

## Why

Every board belongs to an organization, and Armature shows each person only their own organization's boards. To do that it needs to know who is asking. A token is refused when it has expired, or when it was not issued by this Armature's issuer for this API.

## What you can do

- In a browser, open the resource again: you are taken to the sign in page, and back afterwards.
- From a script, the `.http` walkthrough, or an agent, get a bearer token from this Armature's issuer (the device authorization flow on the `armature-cli` client works from any terminal) and send it as `Authorization: Bearer <token>`.
- If the response has `WWW-Authenticate: Bearer error="invalid_token"`, the token you sent was refused: get a new one.

## For the assistant

Do not retry with the same credentials. Tell the person they need to sign in (or that their session has ended) and offer to continue once they have.
