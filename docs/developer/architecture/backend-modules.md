---
title: Backend modules
description: The Spring Modulith modules of the backend, what each owns, and the rules between them.
topic: concept
---

# Backend modules

The backend is one Spring Boot application divided into **application modules** (Spring Modulith). Each is a
package under `com.addf.backend.armature`; its `internal` packages are private, and it names the modules it may
depend on. `ModularityTest` fails the build when a dependency breaks those rules.

[![Backend modules, without the shared foundations](../../architecture/modules/components-overview.svg)](../../architecture/modules/components-overview.svg)

The picture leaves out the foundations nearly every module uses: `identity`, `tmf`, `problem`, `lifecycle`, and
`patterns`.

| Module | Owns |
| --- | --- |
| `board` | Boards, rows, gadget instances, board compositions, and the board lifecycle |
| `identity` | The OIDC issuer, sign in, roles, `AccessPolicy`, sharing, row level security |
| `answer` | The assistant's answers and pinned answers that keep themselves current |
| `agent` | The assistant: AG-UI chat, its tools, help as MCP resources |
| `capability` | Manifests, the registry, the capability lifecycle, commands, settings, MCP Apps |
| `datasource` | Data source strategies (static, REST, dataset, MCP tool, A2A skill), endpoints and the hosts they may be on, and datasets |
| `stream` | The Server Sent Events stream per board |
| `hub` | Webhook subscriptions to Armature's events |
| `channel` | Notices, routing, renderers, channels, digests |
| `audit` | Who did what, and whether it was allowed |
| `a2a`, `a2aclient`, `mcpclient`, `mcpapp` | The agent protocols, both directions |
| `model` | Model providers and the fallback chain |
| `tmf`, `problem`, `lifecycle`, `help` | Shared rules: TMF 630 queries and patches, RFC 9457 problems, the lifecycle engine, the help catalog and its search (see [The assistant and the guides](the-assistant-and-the-guides.md)) |
| `patterns` | Annotations that tie code to the pattern catalog |
| `config`, `demo` | Web configuration and OpenAPI; the demo services |

## The rules

- **Talk through events.** A module reacts to another's change by listening to its domain event after commit
  (`@ApplicationModuleListener`), not by calling into it. Events are recorded in the same transaction as the change.
- **Hexagonal roles are marked** with jMolecules (`@PrimaryAdapter`, `@SecondaryPort`, ...). A port is added only
  when two implementations exist or are planned.
- **New behavior is a new class found by type.** A data source, channel, gadget, lifecycle state, or model provider is
  a new class in a registry keyed by `@type`, never a new branch in a `switch`.
- **Code teaches.** A class that implements a design pattern carries `@DesignPattern` and `@SolidPrinciple`, and its
  Javadoc says Pattern, Principle, Why here, How to extend. The [pattern catalog](https://github.com/jayhamilton/armature/blob/main/docs/patterns/README.md) is
  generated from them.

Each module has a generated diagram in [`docs/architecture/modules`](https://github.com/jayhamilton/armature/blob/main/docs/architecture/modules).

## Related topics

- [Architecture overview](overview.md)
- [Ways to extend Armature](../extend/ways-to-extend.md)
