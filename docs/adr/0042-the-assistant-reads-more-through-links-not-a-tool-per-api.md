# 42. The assistant reads more of Armature through links, not a tool per API

## Status

Accepted (SPEC-INC-20, 20a, asked for by the owner on 2026-12-30). Extends ADR-0029.

## Context and Problem Statement

Asked *What capabilities are configured?*, the assistant answered from the guide and said it had no tool to check. Its
only reading tool, `navigate_boards`, followed board links, although ADR-0029 and the plan have every client, person or
agent, follow the links of board **and** capability resources. The owner asked whether every API should be a tool. How
should the assistant read the rest of Armature?

## Considered Options

1. A tool per API, or per resource (`list_capabilities`, `read_capability`, ...).
2. Generic HTTP tools (`get` on any href).
3. `navigate_boards` follows more hrefs: a module that owns a family of resources implements the agent module's
   `NavigableResources` port, and the start of navigation links to each family.

## Decision Outcome

Chosen option 3, first for the capabilities (`/capability`, `/capability/{id}`, implemented by `CapabilityNavigation`).

- **Reads go through links,** read as the person, with the links that person is offered. A family the person may not read
  is not offered.
- **Changes stay as they are:** a board changes through a proposal (`compose_board`) or one gadget at once with undo
  (`update_gadget`). Administrative changes (registering, activating, or disabling a capability, roles, webhooks, approved
  hosts) are not tools: a person makes them.
- **Secrets stay out:** nothing that holds a secret (a webhook's secret, a setting's value) is read into the model's context.

### Consequences

- Good: the tool count stays the same, which the tool selection evaluation shows matters for a small model.
- Good: a new family of resources is a new `NavigableResources`, with no new tool and no change to the agent module.
- Good: outside MCP clients get the same reading, since the MCP server offers the same tools.
- Bad: `navigate_boards` is now a little misnamed. Renaming it would make the earlier evaluation results harder to compare,
  so it keeps its name until a rename is measured.
- Bad: the tool's description grows with each family. If it grows past a few families, the start of navigation, not the
  description, should carry what each holds.
- Neutral: option 2 was not chosen for the reason ADR-0029 gives: the model would have to know the API instead of following it.

## More Information

`NavigableResources`, `CapabilityNavigation`, `AgentTools`, `docs/agent/tool-selection.md` (the *capabilities* requests).
