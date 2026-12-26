# SPEC-DOCS-01: Topic based user and developer guides, and an explicit OpenAPI description

Status: **decided on 2026-12-26 under [ADR-0025](../../docs/adr/0025-increments-proceed-without-approval.md).**
Not an increment of the plan (INC-10 was its last); the owner asked for it on 2026-12-26. Started from `1572a44`
(INC-10 complete, PR #67).

The owner's ask: the Docusaurus guide reworked in a topic based authoring style, like MadCap Flare, presenting
information to users and to developers. The user guide holds topics on how to use the platform. The developer guide
starts simple, with the minimal topics a developer needs to understand the architecture and how it can be extended.
And an explicit OpenAPI specification.

## Goal and vision outcome

Every outcome of the vision is only as useful as people's ability to use it and other teams' ability to extend it.
This change makes both readable from one site, and makes the REST contract a file other teams can generate clients
from and review in a pull request.

## Split (decision 1)

| Part | Scope |
| --- | --- |
| **docs-a** | The OpenAPI description, generated from the code and committed as `contracts/openapi/armature.openapi.yaml`, with a test that fails when the two differ; springdoc's output made complete (success answers, problems, TMF 630 query parameters, patch bodies, security, stable operation ids) |
| docs-b | The topic based site: a user guide of concept and task topics in `docs/help/concepts` and `docs/help/tasks`, the existing reference topics (problems, gadgets, link relations) kept where they are, and a short developer guide in `docs/developer`, with the OpenAPI description rendered as reference topics; one table of contents per audience |
| docs-c | The report |

## Decisions taken

1. **Three parts,** so the API change (backend code) merges on the backend checks before the site is reworked.
2. **The OpenAPI description is generated, then committed** (not written by hand). springdoc already describes the
   controllers; a hand written file would drift. `OpenApiContractTest` reads `/openapi.yaml` from the running
   application and compares it with the committed file; `-Dopenapi.write=true` rewrites it. Recorded as ADR-0034.
3. **What springdoc misses is added by customizers, not by annotating every operation.** The TMF 630 query map, JSON
   tree bodies, `Content-Type` as a parameter, missing success answers, and unstable operation ids are the same on
   every controller, so one rule each in `OpenApiConfig`. Where only the code knows (which creates answer 201, which
   reads return which representation), the controller says so with springdoc's own `@ApiResponse`.
4. **Security comes from the identity module,** from the same path lists the filter chain uses, so the description
   cannot call a path open that the chain closes.
5. **The demo services (`/demo/**`) are left out of the description.** They stand in for outside systems and have
   their own manifests; they are not Armature's API.
6. **User topics live in the help catalog** (`docs/help/concepts`, `docs/help/tasks`), sections the backend already
   serves at `/help/<section>/<slug>` and offers to the assistant as `help://` resources. One source, three readers, as
   the plan's "User guide site" requires. They stay plain CommonMark so the backend and the assistant read them as
   written.
7. **The developer guide is a second docs instance** (`docs/developer`, routed at `/developer`), written as new
   topics that link to the existing ADRs, diagrams, and reference pages on GitHub rather than moving them, since those
   are also read in the repository.
8. **Flare's ideas, mapped:** topic types (concept, task, reference) in front matter and in the JSON-LD; one table of
   contents per audience (sidebars); snippets as MDX partials in the developer guide only (the help catalog must stay
   plain markdown); "related topics" at the end of each topic instead of transclusion in the user guide.
9. **No new dependency.** The API reference topics are generated from the committed YAML by a small script, using the
   YAML parser Docusaurus already brings.

## Tests and checks

- `OpenApiContractTest`: the committed description equals the running application's; the description validates as
  OpenAPI 3.1 (checked locally with `openapi-spec-validator`).
- The site build fails on a broken link (already), and the problem page check still passes.

## Docs to update

`docs/api/README.md` (the description's path), `contracts/README.md`, `backend/README.md`, `docs/help/README.md`,
`docs/site/README.md`, `docs/README.md`.
