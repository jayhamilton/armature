---
type: https://jayhamilton.github.io/armature/problems/delegation-required
title: Only an agent acting for a person may call this
status: 403
code: ARM-A2A-403-DELEGATION-REQUIRED
---

# Only an agent acting for a person may call this

## What happened

A request reached Armature's A2A endpoint with a token that names a person but no agent acting for them. The endpoint is for other organizations' agents, and each request must say both who the agent is and whom it acts for.

## Why

Armature carries out an agent's request as the person it acts for, and caps it by what the person and Armature's issuer allowed that agent. A token that names only a person cannot say which agent is asking, so nothing could be capped. People use Armature through its own apps, or through an MCP client, instead.

## What you can do

- If you are building a peer agent, register it as a client with Armature's issuer, get a token of its own with client credentials, and exchange the person's token for one that names both (OAuth 2.0 token exchange, with your token as the actor token). The agent card's security scheme describes the steps.
- If you are a person, use the Armature app or an MCP client; they work with your own token.

## For the assistant

Say that the A2A endpoint only accepts agents acting for a person, and point to the token exchange described in the agent card. Nothing was changed.
