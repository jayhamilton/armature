---
title: Write a capability
description: Add a service to Armature with one manifest, register it, and see its gadget in the library.
topic: task
---

# Write a capability

A capability is Armature's plugin: one JSON manifest that says where a service is, the data it offers, the gadgets that show that data,
the commands it carries out from a gadget's menu, its settings, its help, and, if it is trusted and you want them, assistant skills. No Armature code changes.
The capability is the whole extension and works without any skill.

## Steps

1. **Start from an example.** Copy [`contracts/capabilities/examples/weather.json`](https://github.com/jayhamilton/armature/blob/main/contracts/capabilities/examples/weather.json),
   or a folder under [`capabilities/`](https://github.com/jayhamilton/armature/blob/main/capabilities) (`hosting` uses every contribution point), and give it your
   own `id`.
2. **Point it at your service:** an endpoint with its address and, if it has one, a `health` path. The address must
   be on `armature.datasource.allowed-hosts` if it is outside Armature.
3. **Offer data:** a data source that reads a path and maps its answer, with a description the assistant can choose by.
4. **Give it a gadget and help:** a gadget type on a built in element (`@baseType`), using that data source, with a
   help page.
5. **Register it** as a Capability Admin (`erin@example.com` in the demo): the Capabilities tab, or
   `POST /capability` as in [`backend/http/capabilities.http`](https://github.com/jayhamilton/armature/blob/main/backend/http/capabilities.http). A refusal lists every
   problem with its JSON Pointer. Activate it, open the gadget library, and add your gadget.
6. **Add a command** once the read side works: a request to your service, placed on `gadget/header` with a `when`
   clause, and any settings it needs.
7. **Optionally, add an assistant skill** if the assistant has the data and tools but answering well takes several steps
   in a certain order: a `SKILL.md` listed under `contributes.skills`, in a `trusted` capability. Skip this step when
   the assistant already answers well. See [Add an assistant skill](teach-the-assistant-a-skill.md).

A coding assistant can do these steps with you: the repository's `armature-create-capability` Claude Code skill, in
[`.claude/skills`](https://github.com/jayhamilton/armature/blob/main/.claude/skills/armature-create-capability/SKILL.md),
walks through them and checks the manifest with `scripts/check-manifest.sh`. It helps you write the capability; it is not
part of it, and Armature never reads it.

### If your service already speaks MCP or A2A

An MCP server needs only `{ "id": "status-map", "mcpServer": "https://.../mcp" }`; Armature reads its tools and MCP
App views when it registers. An A2A agent is named under `contributes.agents` and read by an `A2aSkillSource`.
See `capabilities/status-map` and `capabilities/support-engineers`.

## Result

Your service's gadget is in every host's library, the assistant can answer from its data and is given its assistant skills if it has any, and
disabling the capability takes it all away again.

## Reference

- [Manifest reference](https://github.com/jayhamilton/armature/blob/main/docs/extension/manifest-reference.md): every member, activation events, `when` clauses.
- [Contribution points](https://github.com/jayhamilton/armature/blob/main/docs/extension/contribution-points.md)
- [The manifest schema](https://github.com/jayhamilton/armature/blob/main/contracts/capabilities/capability-manifest.v1.schema.json)
