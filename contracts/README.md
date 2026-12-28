# Contracts

Contracts are the single definitions every stack reads, so the backend, every web host, and every
capability agree on what a board, a lifecycle, or an event is without copying it.

Planned contents: `lifecycles/*.json` (machine definitions tested against the Java engine, the
XState machines, and the link rules), JSON Schemas for gadgets, events, and capability manifests,
and the link relation catalog.

**Boundary rule:** contracts depend on nothing else in this repository. Every stack may read them.

## Contents

| Folder | What | Since |
| --- | --- | --- |
| `capabilities/` | The capability manifest schema (`capability-manifest.v1.schema.json`) and examples; `ManifestSchemaTest` keeps it and the backend's `ManifestValidator` naming the same members | INC-06a |
| `openapi/` | The OpenAPI 3.1 description of the REST API (`armature.openapi.yaml`), generated from the code; `OpenApiContractTest` fails when it and the running application differ, and `./mvnw test -Dtest=OpenApiContractTest -Dopenapi.write=true` rewrites it ([ADR-0034](../docs/adr/0034-openapi-description-generated-and-committed.md)) | DOCS-01 |
| `themes/` | The built in themes (`themes.json`): each one's mode and a value for every `--app-*` color the hosts draw with. `@armature/core`'s `themes.test.ts` checks that its copy, `web/hosts/look.css`, and this file agree, and that every theme is readable ([SPEC-INC-17](../.work/specs/SPEC-INC-17.md)) | INC-17a |
| `events/` | One JSON Schema per domain event, named `<type>.v<version>.schema.json`; `BoardEventContractTest` checks each board event against its schema. Catalog: [`docs/api/events`](../docs/api/events/README.md) | INC-02b |

More arrives as resources, lifecycles, and link relations are defined.
