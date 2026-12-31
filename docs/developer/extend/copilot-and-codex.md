---
title: Use Copilot and Codex
description: What GitHub Copilot and OpenAI Codex can do with Armature today, how to connect Copilot, and what is not built yet.
topic: task
---

# Use Copilot and Codex

Another company's AI can sit in two places:

- **Outside**, as an app that uses Armature's tools: it reads and changes boards for the person who signed in.
- **Inside**, as the model that answers in Armature's own assistant.

Solid lines work today. Dashed ones are options nobody has built yet.

[![AI options: Copilot and Claude Desktop use Armature's tools; the assistant answers with Ollama or Anthropic; Codex, OpenAI models, and the Copilot SDK are not built](../../architecture/c4/ai-options.svg)](../../architecture/c4/ai-options.svg)

| | Outside: uses Armature's tools | Inside: answers for the assistant |
| --- | --- | --- |
| **GitHub Copilot** | **Available** in VS Code and Copilot CLI, over MCP | Not built. Possible through the Copilot SDK |
| **OpenAI Codex** | Not built. Codex needs an MCP connection Armature does not offer yet | Not built. Possible with OpenAI's models through the OpenAI API |
| Claude Desktop, other MCP clients | Available where the client supports SSE and a bearer token. Claude Desktop also draws Armature's chart and board summary views: see [Show Armature in Claude or ChatGPT](/tasks/show-armature-in-claude-or-chatgpt) in the user guide | |
| Ollama, Anthropic | | **Available**: [model fallback](https://github.com/jayhamilton/armature/blob/main/docs/agent/model-fallback.md) |

## Connect Copilot

Armature's MCP server is at `/sse`. It needs a token from Armature's own sign in, and acts as the person who got it.

1. Ask for a code:

   ```bash
   curl -d client_id=armature-cli -d scope=profile http://localhost:8080/oauth2/device_authorization
   ```

2. Open the answer's `verification_uri_complete` in a browser, sign in, check that the code on the page is the
   answer's `user_code`, and select **Allow**. The browser then says that you are signed in.
3. Exchange the answer's `device_code` for a token, and copy the `access_token`:

   ```bash
   curl -d grant_type=urn:ietf:params:oauth:grant-type:device_code -d client_id=armature-cli \
     -d device_code=<device_code> http://localhost:8080/oauth2/token
   ```

4. Give Copilot the address and the token.

   In **VS Code**, add this to `.vscode/mcp.json`. VS Code asks for the token, so it is not in the file:

   ```json
   {
     "inputs": [
       { "type": "promptString", "id": "armature-token", "description": "Armature access token", "password": true }
     ],
     "servers": {
       "armature": {
         "type": "sse",
         "url": "http://localhost:8080/sse",
         "headers": { "Authorization": "Bearer ${input:armature-token}" }
       }
     }
   }
   ```

   In **Copilot CLI**, which keeps the token in `~/.copilot/mcp-config.json`:

   ```bash
   copilot mcp add --transport sse --header "Authorization: Bearer <access_token>" armature http://localhost:8080/sse
   ```

5. Ask Copilot something like "Which boards do I have in Armature?"

Copilot then has the tools `navigate_boards`, `compose_board`, `update_gadget`, `answer_with_gadget`,
`search_help`, `present_board_summary`, and `present_chart`. It can do what the person may do, and no more. Its changes to a
board, `update_gadget`'s too, are proposals that wait for the person.

**A token lasts five minutes** and cannot be renewed, so a longer session needs a new one. That makes this good for
trying out, not yet for daily work.

The connection was checked with a plain MCP client over SSE, not with Copilot itself.

## What Codex needs

[Codex connects](https://developers.openai.com/codex/mcp) to MCP servers it starts itself, or over **streamable HTTP**.
Armature offers only the older SSE transport. Setting `spring.ai.mcp.server.protocol=STREAMABLE` is not enough: the
backend then does not start, because `McpIdentityConfiguration`, which tells each tool who is asking, is written for
SSE. The work is the same identity step on Spring AI's streamable HTTP transport, with the MCP authorization and
penetration tests run against it.

## What a model provider needs

The assistant tries the providers named in `armature.model.chain`, in order. A new one is a `ChatModel` built in
`ModelProvidersConfiguration` under its own id; neither the chain nor the assistant changes.

- **OpenAI's models.** Codex is an agent, not a model, so the assistant would use OpenAI's models through the OpenAI
  API, with an API key and its costs. It needs Spring AI's OpenAI module. The same provider would reach a company's
  OpenAI compatible gateway.
- **Copilot.** GitHub Models, the plain model API, [was retired on July 30, 2026](https://docs.github.com/en/github-models).
  The [Copilot SDK](https://github.com/github/copilot-sdk) has a Java version, and needs a Copilot subscription or your
  own key for a model provider. It runs a whole agent rather than one model, so it does not fit `ChatModel` directly,
  and it is a new dependency that the dependency policy would have to accept first.

Both send the person's question, and the board data the tools return, to an outside company. The default, Ollama,
keeps them on your own machine.

## Related topics

- [Ways to extend Armature](ways-to-extend.md)
- [Identity and access](../architecture/identity-and-access.md)
- [Architecture overview](../architecture/overview.md)
