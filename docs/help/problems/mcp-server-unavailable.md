---
type: https://jayhamilton.github.io/armature/problems/mcp-server-unavailable
title: The MCP server did not answer
status: 502
code: ARM-MCP-502-UNAVAILABLE
---

# The MCP server did not answer

## What happened

Armature tried to reach an MCP server for a capability, and the server did not answer, or did not answer as an MCP server should. The `detail` names the server's address and what went wrong (for example, the connection was refused, the request timed out, or the server answered something that is not MCP).

## Why

A capability can be an MCP server: Armature reads the server's name and tools when the capability is registered, checks that it answers when the capability activates, and calls its tools for data views, the assistant, and app gadgets. When the server is down, restarting, or at a different address, none of that can happen. When this happens at registration, nothing is stored.

## What you can do

- Check that the server is running and that the address in the manifest's `mcpServer` (or `contributes.mcpServers`) is its streamable HTTP address, often ending in `/mcp`.
- Try again in a moment: Armature opens a fresh connection on the next call.
- If the capability is `FAILED`, retry it from Configuration, Capabilities once the server answers.

## For the assistant

Say which MCP server did not answer, from the `detail`, and that nothing was changed. Suggest checking that the server runs at that address, then retrying.
