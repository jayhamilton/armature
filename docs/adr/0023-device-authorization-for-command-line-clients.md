# 23. Device authorization for command line and agent clients

## Status

Accepted (decided by the owner on 2026-12-19 with SPEC-INC-01c, decision 8; first implemented in
INC-01c)

## Context and Problem Statement

Once the board resources need a signed in user, the `.http` walkthrough, curl, scripts, and later
MCP clients in a terminal need a way to get a token. They have no browser of their own to receive
a redirect, and a shortcut that issues tokens without signing in would be a hole if it ever reached
production.

## Decision Drivers

- Standard OAuth 2.1 only; nothing that has to be switched off before production.
- Works from any terminal, and from a command line MCP client in INC-07.
- The walkthrough stays replayable by `HttpFileTest` in every build.

## Considered Options

- The OAuth device authorization grant (RFC 8628) on a public client, `armature-cli`.
- Copying a token out of a browser session by hand.
- A development only endpoint that issues tokens for a named user.

## Decision Outcome

Chosen option: device authorization, because the person signs in where they normally do (the
issuer's page in a browser), confirms the short code on the consent page, and the terminal gets a
token from the standard token endpoint.

- `armature-cli` is a public client (no secret). Spring Security authenticates public clients
  only through PKCE, so `DeviceClientAuthentication` identifies one by `client_id` on the device
  authorization and device code token requests, following the Spring Authorization Server
  project's device grant sample.
- Access tokens name the audience `armature`, which the resource server requires.
- The consent page stays on: it is where the person sees which client asked, which is the
  protection against someone else's code being approved by mistake.
- `HttpFileTest` performs the browser step itself (`# @approve-device`), as a signed in test user.

### Consequences

- Good: the same flow serves the walkthrough, scripts, and command line agents.
- Bad: a person has to switch to a browser once per token; tokens last minutes, and refresh tokens
  for public clients are not issued.

## More Information

`backend/http/board-resources.http`, `SignInFlowTest`, ADR-0011.
