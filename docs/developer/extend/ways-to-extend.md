---
title: Ways to extend Armature
description: Choose how to add what you need, from a manifest with no code to a new class in the backend.
topic: concept
---

# Ways to extend Armature

Start at the top of this table and go down only when the row above cannot do it. Most teams never leave the first row.

| You want to | Add | Code? | Topic |
| --- | --- | --- | --- |
| Put your service's data, gadgets, commands, and help in Armature | A **capability manifest** | No: JSON, registered at runtime | [Write a capability](write-a-capability.md) |
| Bring a service that already speaks MCP or A2A | A manifest that names the MCP server or the agent card | No | [Write a capability](write-a-capability.md) |
| Draw data in a way no gadget can (a gauge, a map) | A **gadget element** in `@armature/elements` | TypeScript | [Add a gadget element](add-a-gadget-element.md) |
| Reach data in a new way (a queue, a database) | A **data source strategy** | Java, one class | [Add a data source strategy](add-a-data-source-strategy.md) |
| Use Armature from Copilot, or answer with another model | Nothing for Copilot; a **model provider** for a model | None, or Java | [Use Copilot and Codex](copilot-and-codex.md) |
| Expose a new kind of resource | A **REST resource** | Java | [Add a REST resource](add-a-rest-resource.mdx) |

Each of these is found by its type in a registry, so adding one changes no existing code: no host knows a capability
by name, no gadget knows its data source, no data source knows another. Tests such as `DataSourceOpenClosedTest`
fail if that stops being true.

The repository also has a skill for each, in [`.claude/skills`](https://github.com/jayhamilton/armature/blob/main/.claude/skills), that walks an assistant (or you)
through the same steps: `armature-create-capability`, `armature-add-gadget`, `armature-add-data-source`,
`armature-add-rest-resource`, and more for events, lifecycles, channels, and problem types. `armature-create-capability`
also carries a sample MCP server to copy and a script that checks a manifest without a running Armature. A check in CI
(`.claude/skills/check`) fails when a skill names a file, class, or test that no longer exists.

## Related topics

- [Backend modules](../architecture/backend-modules.md)
- [Extension guide in the repository](https://github.com/jayhamilton/armature/blob/main/docs/extension/README.md)
