# INC-06a: Manifests and the capability registry

Spec: [`.work/specs/SPEC-INC-06.md`](../../.work/specs/SPEC-INC-06.md), the INC-06a section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/06a-manifests`, from `d48b193`
(INC-05 complete, PR #41).

## 1. Goal and vision link

The first step of capability manifests: a service can describe itself in a manifest, a Capability Admin
registers it, and Armature checks it whole and keeps its lifecycle. Nothing is contributed yet (06b). Serves
**consolidation**: adding a service becomes a manifest, not a portal (ADR-0012).

## 2. What was built

| Piece | Contents |
| --- | --- |
| Contract | [`contracts/capabilities/capability-manifest.v1.schema.json`](../../contracts/capabilities/capability-manifest.v1.schema.json) (JSON Schema 2020-12) with a valid and an invalid example. The manifest follows the plan's VS Code shape: identity, `engines`, `activationEvents`, `capabilityDependencies`, and `contributes` with `endpoints`, `dataSources`, `gadgets`, `commands`, `menus`, `configuration`, and `help` |
| `capability` module | `CapabilityManifest` (records read with Jackson), `Capability` (aggregate: manifest, state, failure, settings), `CapabilityRegistry` (register, upgrade, activate, retry, disable, enable, unregister), `CapabilityStateChanged` (an in process event for 06b) |
| Validation | `ManifestValidator`, in house: required members, types, unknown members refused, id and name patterns, semver, unique ids, every reference inside the manifest declared, known menu locations (`gadget/header`) and activation events, settings in the dynamic form's shape, and every `when` clause parsed. All problems come back at once with JSON Pointers. `SemverRange` checks `engines.armature` against `armature.capability.engine-version` (1.0.0) |
| `when` clauses | `WhenClause` (Interpreter pattern): `==`, `!=`, `&&`, `||`, `!`, parentheses, context keys, literals, bare words as strings on the right, as in VS Code. Parsed at registration; evaluated from 06c |
| Lifecycle | `CapabilityState` (sealed, State pattern) and `CapabilityLifecycle`: `DISCOVERED`, `VALIDATED`, `INACTIVE`, `ACTIVATING`, `ACTIVE`, `FAILED`, `DISABLED`. `contributes()` is true for `INACTIVE`, `ACTIVATING`, and `ACTIVE` (decision 7) |
| Storage | `CapabilityRepository` with an in memory adapter and a PostgreSQL one (`V9__capability.sql`, manifest and settings as JSONB, compare and set on `version`) |
| Resource | `GET /capability`, `GET /capability/{id}`, `POST /capability`, `PUT /capability/{id}/manifest`, `POST /capability/{id}/activate`, `/retry`, `/disable`, `/enable`, `DELETE /capability/{id}`. Changes need `capability:manage`; links `arm:activate`, `arm:retry`, `arm:disable`, `arm:enable`, and `arm:unregister` appear only for those who hold it, and only in states that allow them |
| Problems | `capability-manifest-invalid` (422), `capability-incompatible` (422), `capability-already-registered` (409, link `capability`), with help pages |
| Identity | Demo user `erin@example.com`, Capability Admin (platform scope) |
| Docs | Six relation pages (`activate`, `retry`, `disable`, `enable`, `unregister`, `capability`), the link relation and TMF 630 conformance tables, `backend/http/capabilities.http`, the contracts and capabilities READMEs |

## 3. Diagrams changed

New: state diagram [capability](../architecture/state/capability.svg) (written by `CapabilityLifecycleTest`),
module `capability`. Changed: module overview.

## 4. Decisions

Spec decisions 1 to 5 are carried out here; no ADR. Worth revisiting first: **decision 3, no JSON Schema
library**. The schema is the contract other teams read; the backend checks the same rules in house, and
`ManifestSchemaTest` fails if the two name different members. A validator library would remove that test,
but the dependency policy lists none.

**Size (decision 15, amended):** about 3,900 changed lines, over the 1,500 guideline: about 2,200 of code,
600 of tests, and 1,150 of spec, schema, walkthrough, and help pages. The validator could not be split off
without shipping a registry that stores any manifest.

`ENABLE` and unregistering (decision 5) are additions to the plan's lifecycle: the plan has no way back
from `DISABLED`.

## 5. Evidence

- `CapabilityApiTest`: Erin registers the contract's example, it is `INACTIVE` with `arm:activate`,
  `arm:disable`, and `arm:unregister`; she activates, disables, enables, and removes it from the links.
  Alice reads it with `self` only and is refused changes (`not-permitted`); an invalid manifest comes back
  with every problem; one for Armature `^2.0.0` is refused and nothing is stored; a second registration of
  an id is refused with a link to the first, and an upgrade to 1.1.0 returns it to `INACTIVE`.
- `ManifestValidatorTest`, `ManifestSchemaTest`, `WhenClauseTest`, `SemverRangeTest`, `CapabilityLifecycleTest`.
- `CapabilityRepositoryContract` in memory; on PostgreSQL in CI (no Docker here).
- `HttpFileTest` replays `capabilities.http`.
- The backend suite passes locally (309 tests), except `ModuleDocumentationTest`, which fails on this
  machine before and after the change (its module canvas step cannot read the generated Javadoc file under
  the local JDK); GitHub checks on the pull request.

## 6. Not done and why

- **Contributions** (gadget types, data sources, help, endpoints, activation events) are 06b; commands,
  menus, and settings 06c; the web 06d and 06e.
- **Activation always succeeds** in 06a: checking dependencies and endpoint health arrives with endpoints
  in 06b.
- **The `capability` module canvas** (`module-capability.adoc`) is not committed: it is written by the same
  step of `ModuleDocumentationTest` that fails locally. The module diagram itself is generated and rendered.

## 7. Next part's entry criteria

06b (contributions and the four demo capabilities) starts from this merge with every check green.
