# 34. The OpenAPI description is generated from the code and committed

## Status

Accepted (SPEC-DOCS-01, decision 2, taken under ADR-0025 on 2026-12-26).

## Context and Problem Statement

The owner asked for an explicit OpenAPI specification. springdoc already serves a description at `/openapi`, but only
from a running backend, and what it produced was incomplete: no success answers on most operations, the TMF 630
query described as one required map parameter, JSON trees described by their Java properties, and operation ids such
as `list_6` that changed when a controller was added. How does Armature get a specification that other teams can
read, review, and generate clients from, and that stays true?

## Decision Drivers

- The specification must match the code, now and after every change.
- A change to the API should show up as a change to a file in the same pull request.
- No new dependency (ADR-0005).

## Considered Options

1. Write `armature.openapi.yaml` by hand (design first).
2. Keep only the runtime description.
3. Generate the description from the code, commit it, and fail the build when they differ.

## Decision Outcome

Option 3. `contracts/openapi/armature.openapi.yaml` is what `/openapi.yaml` serves; `OpenApiContractTest` fails when
they differ and rewrites the file with `-Dopenapi.write=true`. `OpenApiConfig` adds the conventions every operation
shares (problems, TMF 630 query parameters, patch bodies, ETag and Location headers, stable operation ids, sorted
output); `OpenApiSecurity` in the identity module adds who must be signed in, from the filter chain's own lists.

### Consequences

- Good: the contract is a file; an API change without its description change fails the build.
- Good: operation ids are the handler's name and resource (`listBoard`), stable for generated clients.
- Bad: the description says what the code says. A resource returned as a map (audit events, capability tools, gadget
  types) is described as any JSON object until it gets a typed representation.
- The demo services are left out; they stand in for outside systems.

## More Information

`docs/developer` (the API reference topics are generated from the committed file), `contracts/README.md`.
