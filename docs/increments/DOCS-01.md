# DOCS-01: Topic based user and developer guides, and an explicit OpenAPI description

Spec: [`.work/specs/SPEC-DOCS-01.md`](../../.work/specs/SPEC-DOCS-01.md), under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Not an increment of the plan: the owner asked for it
on 2026-12-26, after INC-10. Parts: docs-a (PR #68), docs-b (this).

## 1. Goal and vision link

Every outcome of the vision is only as good as people's ability to use it and other teams' ability to extend it. One
site now serves both audiences, written as topics, and the REST contract is a file.

## 2. What was built

### The OpenAPI description (docs-a, PR #68)

`contracts/openapi/armature.openapi.yaml`: OpenAPI 3.1, 79 operations on 57 paths, 47 schemas, generated from the
code. `OpenApiContractTest` fails when it and the running application's `/openapi.yaml` differ; springdoc's output
was completed by `OpenApiConfig` (problems, TMF 630 query parameters, 201, 204, 206, ETag and Location headers, patch
bodies, HAL links, enum path variables, stable operation ids) and `OpenApiSecurity` (who must sign in, from the
filter chain's own lists). ADR-0034.

### The guides (docs-b)

| Guide | Where | Holds |
| --- | --- | --- |
| User guide | `docs/help` (concepts, tasks, and the existing reference), site root | 12 concept topics and 20 task topics, grouped in the table of contents by what a person is doing: get started, boards and gadgets, board states and sharing, working offline, the assistant, data and capabilities, notifications, and reference (problems and help, glossary, 12 gadgets, 29 problems, 29 link relations) |
| Developer guide | `docs/developer`, `/developer` | Start here, run Armature locally, five architecture topics (overview, backend modules, resources links and problems, identity and access, web hosts and sync), five extension topics (ways to extend, write a capability, add a gadget element, add a data source strategy, add a REST resource), REST conventions, and the API reference |
| API reference | generated into `docs/developer/api/reference` on every build | One reference topic per area (23) and one for the schemas, from the committed OpenAPI description |

### How "topic based, like MadCap Flare" was applied

| Flare idea | Here |
| --- | --- |
| Topics of one type each | Front matter `topic: concept`, `task`, or `reference`; templates in [`docs/help/README.md`](../help/README.md) |
| A table of contents per output | `sidebars.js` (users), `sidebars-developer.js` (developers) |
| Snippets | MDX partials in `docs/developer/_snippets`, used by several developer topics. The user guide stays plain markdown, because the backend and the assistant read it as written, so it repeats a sentence instead |
| Cross references and related topics | Every topic ends with **Related topics**; problem links use the problem's own title |
| Glossary | [`concepts/glossary.md`](../help/concepts/glossary.md) |
| Single source, several outputs | A user topic is a site page, `/help/<section>/<slug>` on the backend, and a `help://` MCP resource for the assistant |
| Structured output | JSON-LD per topic type: `HowTo` for tasks, `TechArticle` otherwise, with the audience |

## 3. Diagrams changed

None. The developer guide embeds the current container view.

## 4. Decisions

ADR-0034 (the OpenAPI description is generated and committed). Spec decisions 1 to 9.

## 5. Evidence

- `OpenApiContractTest` on both CI operating systems; the description validates with `openapi-spec-validator`.
- The site builds with broken links failing the build, and every problem type still has its page.
- The user topics were written from the React host's on screen labels and the increment reports, and name what has
  no screen yet.

## 6. Not done and why

- **Publishing:** GitHub Pages is still off for the repository; turning it on is the owner's setting.
- **No screenshots:** the topics name on screen labels instead, since screenshots go stale with every UI change.
- **Typed answers missing in the description:** audit events, capability tools, gadget types, manifests, and MCP App
  tool calls are maps in the code, so the description says "any JSON object" for them.
- **MCP, A2A, AG-UI, and SSE** are described in prose and in their own documents, not in the OpenAPI description.
- **Screens that do not exist** (sharing, notification preferences, digests) are written as API tasks, and say so.
- **The developer guide links to the repository** for ADRs, diagrams, and increment reports instead of moving them.

## 7. Next

None planned.
