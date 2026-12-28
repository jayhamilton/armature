---
title: Ways to extend Armature
description: Choose how to add what you need, from a manifest with no code to a new class in the backend.
topic: concept
---

# Ways to extend Armature

Armature is built to be extended while it runs. For most services the whole extension is one **capability**, and the
word *skill* only comes up in two other, smaller places.

:::info Capabilities and skills at a glance

| | What it is | Runs where | Needed? |
| --- | --- | --- | --- |
| **Capability** | Armature's plugin. One JSON manifest adds a service's data views, gadget types, commands, settings, help, and MCP Apps to every host, registered and removed at runtime. | Inside Armature | Yes: this *is* the extension |
| **Assistant skill** | A `SKILL.md` that a trusted capability can carry under `contributes.skills`: the steps for one kind of request, in the right order. | Inside Armature, given to its assistant | No. Optional, and only part of a capability, never on its own |
| **Claude Code skill** | A guide in the repository's [`.claude/skills`](https://github.com/jayhamilton/armature/blob/main/.claude/skills), such as `armature-create-capability`, that walks a coding assistant (or you) through writing an extension. | On your machine, while you build | No. A helper for writing, never loaded by Armature |

A capability works fully without any skill: the assistant already answers from its data views, tools, and help. Add an
assistant skill only when the assistant has what it needs but uses it in the wrong order. In the demo, Hosting's skill
took slowdown requests from 10 to 16 right answers of 18.

:::

[![Ways to extend Armature: you, or a coding assistant, write a capability manifest; it adds data views, gadget types, commands, help pages, and skills; people see the gadgets, commands, and help, and the assistant answers from the data views and help and is given the skills](../../architecture/c4/extension.svg)](../../architecture/c4/extension.svg)

Start at the top of this table and go down only when the row above cannot do it. Most teams never leave the first row.

| You want to | Add | Code? | Topic |
| --- | --- | --- | --- |
| Put your service's data, gadgets, commands, and help in Armature | A **capability manifest** | No: JSON, registered at runtime | [Write a capability](write-a-capability.md) |
| Bring a service that already speaks MCP or A2A | A manifest that names the MCP server or the agent card | No | [Write a capability](write-a-capability.md) |
| Optionally, give the assistant the steps your service's requests need, once the capability works | An **assistant skill** (`SKILL.md`) inside that capability, which must be trusted | No: markdown | [Add an assistant skill](teach-the-assistant-a-skill.md) |
| Draw data in a way no gadget can (a gauge, a map) | A **gadget element** in `@armature/elements` | TypeScript | [Add a gadget element](add-a-gadget-element.md) |
| Reach data in a new way (a queue, a database) | A **data source strategy** | Java, one class | [Add a data source strategy](add-a-data-source-strategy.md) |
| Use Armature from Copilot, or answer with another model | Nothing for Copilot; a **model provider** for a model | None, or Java | [Use Copilot and Codex](copilot-and-codex.md) |
| Expose a new kind of resource | A **REST resource** | Java | [Add a REST resource](add-a-rest-resource.mdx) |

Each of these is found by its type in a registry, so adding one changes no existing code: no host knows a capability
by name, no gadget knows its data source, no data source knows another. Tests such as `DataSourceOpenClosedTest`
fail if that stops being true.

## Claude Code skills: help while you build

Assistant skills are for Armature's assistant, at runtime. Claude Code skills are for the coding assistant that writes
the extension, such as Claude Code, and Armature never reads them. The repository has one for most rows of the table, in
[`.claude/skills`](https://github.com/jayhamilton/armature/blob/main/.claude/skills), and each walks an assistant (or you)
through the same steps as the topic it matches: `armature-create-capability`, `armature-add-gadget`,
`armature-add-data-source`, `armature-add-rest-resource`, and more for events, lifecycles, channels, and problem types.
`armature-create-capability` also carries a sample MCP server to copy and a script that checks a manifest without a
running Armature. A check in CI (`.claude/skills/check`) fails when a skill names a file, class, or test that no longer
exists.

## Related topics

- [Write a capability](write-a-capability.md)
- [Add an assistant skill](teach-the-assistant-a-skill.md)
- [Backend modules](../architecture/backend-modules.md)
- [Extension guide in the repository](https://github.com/jayhamilton/armature/blob/main/docs/extension/README.md)
