---
title: Show Armature in Claude or ChatGPT
description: Connect Claude Desktop to Armature, so Claude draws Armature's charts and your board's summary in the conversation, and see what Claude on the web and ChatGPT still need.
topic: task
---

# Show Armature in Claude or ChatGPT

Armature's MCP server offers two views that an AI app can draw inside its own conversation, as
[MCP Apps](https://modelcontextprotocol.io/extensions/apps/overview). You ask the AI app, and the answer is Armature's
own view rather than plain text.

| Ask the AI app for | It shows |
| --- | --- |
| **A chart** of numbers you give it or it found | Armature's bar, area, or pie chart, drawn like the chart gadgets. The app may first ask you whether to show it only in the conversation or to pin it to your Armature board as a gadget |
| **What is on your board** | A summary of your board: its title and its gadgets |

[![Illustration: an AI app's conversation with Armature's bar chart of open tickets by region drawn inside it](../images/armature-chart-in-an-ai-app.png)](../images/armature-chart-in-an-ai-app.png)

The picture is an illustration. The frame stands for the AI app; the chart inside it is Armature's real view, drawn from
what Armature's `present_chart` tool answered.

## Where it works today

| AI app | Today |
| --- | --- |
| **Claude Desktop** | Works, through Claude Desktop's settings file and a small bridge that runs on your computer |
| **Claude on the web or a phone** | Not yet |
| **ChatGPT** | Not yet |

Claude on the web and ChatGPT reach an MCP server from their own servers on the internet, so Armature would need a
public https address, and they sign in to it with their own OAuth sign in. Armature's sign in does not offer them that
yet: it registers no sign in for them, and its tokens last five minutes and cannot be renewed. See
[Claude on the web and ChatGPT](#claude-on-the-web-and-chatgpt) below.

## Before you start

- Armature runs on your computer, at `http://localhost:8080`, and you have an account in it. With the demo, sign in as
  Alice (`alice@example.com`, password `armature-demo`); see [Explore the demo](explore-the-demo.md).
- [Claude Desktop](https://claude.ai/download) is installed, and you are signed in to it.
- [Node.js](https://nodejs.org) is installed, for `npx`, which runs the bridge.
- `curl` is installed, to get a token.

## Steps

1. Ask Armature for a sign in code:

   ```bash
   curl -d client_id=armature-cli -d scope=profile http://localhost:8080/oauth2/device_authorization
   ```

2. Open the answer's `verification_uri_complete` in a browser, sign in, check that the code on the page is the answer's
   `user_code`, and select **Allow**. The browser then says that you are signed in.
3. Exchange the answer's `device_code` for a token, and copy the `access_token` from the answer:

   ```bash
   curl -d grant_type=urn:ietf:params:oauth:grant-type:device_code -d client_id=armature-cli \
     -d device_code=<device_code> http://localhost:8080/oauth2/token
   ```

4. In Claude Desktop, open **Settings**, then **Developer**, and select **Edit Config**. This opens
   `claude_desktop_config.json`.
5. Add Armature to the file, with your token in place of `<access_token>`. If the file already has `mcpServers`, add
   only the `armature` entry inside it.

   ```json
   {
     "mcpServers": {
       "armature": {
         "command": "npx",
         "args": [
           "-y", "mcp-remote", "http://localhost:8080/sse",
           "--transport", "sse-only", "--allow-http",
           "--header", "Authorization:${ARMATURE_AUTH}"
         ],
         "env": { "ARMATURE_AUTH": "Bearer <access_token>" }
       }
     }
   }
   ```

   [`mcp-remote`](https://www.npmjs.com/package/mcp-remote) is the bridge: Claude Desktop starts it, and it passes
   Claude's requests on to Armature's MCP server at `/sse` with your token. The token sits in `env` because Claude
   Desktop on Windows breaks arguments that hold a space.

6. Save the file, quit Claude Desktop completely, and open it again.
7. Ask Claude for a chart, for example *Use Armature to chart open tickets by region as a bar chart: North 12, South 7,
   East 9, West 4.* When Claude asks whether it may use Armature's tool and show its app, select **Allow**.
8. To see your board, ask *What is on my Armature board?*

## Result

The chart, or your board's summary, appears in the conversation, drawn by Armature. If Claude asks where the chart
should go and you choose your dashboard, Armature also pins it to your board as a pinned answer, and the answer in the
conversation names the board. See [Pinned answers](../concepts/pinned-answers.md).

Claude now acts as you in Armature, with your permissions and no more. Besides the two views, it can list and open
your boards and propose changes to them; a change it proposes waits for you to apply it, as the assistant's do.

## Good to know

- **The token lasts five minutes** and cannot be renewed. After that, Claude's requests to Armature are refused. To go
  on, repeat steps 1 to 3, put the new token in the file, and restart Claude Desktop. That makes this good for trying it
  out, not yet for daily work.
- **Keep the token to yourself.** Anyone who has it can act as you in Armature until it ends, and the settings file holds
  it as plain text.
- **The board summary shows the board you last used the assistant on.** Armature learns what is on a board from the
  assistant panel, so send Armature's own assistant one message on that board first. Until then the summary says that
  no board has been synced yet.

## If it does not work

- **Claude does not list Armature's tools:** check that Armature is running (`http://localhost:8080/actuator/health`
  answers `UP`), that `npx` works in a terminal, and that the file is valid JSON. **Settings**, then **Developer**,
  shows whether the server started.
- **The tools worked and now fail:** the token has ended. Get a new one, as above.
- **Claude answers in words but draws no chart:** the view needs an app that shows MCP Apps. Claude Desktop does; Claude
  Code and some other apps show only the words.

## Claude on the web and ChatGPT

Both add an MCP server by its address: Claude as a custom connector, and ChatGPT as a custom MCP server in developer
mode. Both can show these views once connected, because each follows the MCP Apps standard. Two things are missing on
Armature's side:

- **A public https address.** Both connect from the internet, so an Armature on your computer needs a tunnel, such as
  Cloudflare Tunnel or ngrok, and its sign in has to name that address.
- **A sign in they can use.** They sign in with OAuth as apps of their own, and expect to register themselves, or to be
  given a client registered with their callback address, and to renew their token. Armature does not offer either yet.

These steps will be added here when Armature offers that sign in.

## Related topics

- [The assistant](../concepts/the-assistant.md)
- [Pinned answers](../concepts/pinned-answers.md)
- [The App gadget](../gadgets/mcp-app.md)
- [Use Copilot and Codex](https://jayhamilton.github.io/armature/developer/extend/copilot-and-codex) in the developer guide
