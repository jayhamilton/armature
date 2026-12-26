# Dependency audit

Every capability Armature adds should rest on libraries that will still be maintained when the
capability is: consolidation without a new monolith fails if the platform itself accumulates
abandoned code. This page gives every **direct** dependency a verdict against the dependency
policy ([ADR-0005](../adr/0005-dependency-policy.md)) and is re-checked in each increment report.

Audited on 2026-09-26 (INC-00b) against npm and Maven Central metadata; updated in INC-00c and INC-01b.

## Method

- **Criteria (ADR-0005):** backed by a foundation or vendor, or clearly active (a release within 12
  months and more than one maintainer); supports the current Spring Boot major and the current
  major of each UI framework. Anything in the domain path sits behind a port.
- **Verdicts:** **Keep** (meets the policy), **Watch** (meets it today but has a known risk, or
  lags a major version), **Retire** (to be replaced in a named increment), **Remove** (to be
  deleted; no replacement needed).
- "Last release" is the registry's last publish date. npm maintainer counts are publishing
  accounts, which undercount real maintainers of vendor backed packages, so vendor backing is
  judged by the owning organization instead.
- Transitive dependencies are out of scope. Removing or upgrading anything other than
  `ace-editor-builds` is also out of scope for INC-00b; each Watch, Retire, or Remove verdict
  names the increment expected to act on it.

## Backend (`backend/pom.xml`)

| Dependency | Declared | Verdict | Reason |
| --- | --- | --- | --- |
| `spring-boot-starter-parent` | 4.1.0 | Keep | Vendor (Broadcom); current Boot 4 line |
| `spring-boot-starter-web`, `-webflux`, `-restclient`, `-actuator`, `-test` | Boot managed | Keep | Vendor, Boot 4 line. `webflux` supplies the Reactor `Flux` that `AgentService` consumes from Spring AI's streaming chat; the HTTP side is already Spring MVC `SseEmitter` |
| `spring-ai-bom` and the `mcp-server-webmvc`, `model-ollama`, `model-anthropic` starters | 2.0.0 | Keep | Vendor, Boot 4 compatible |
| `spring-ai-a2a-server-autoconfigure` (community) | Removed | **Not adopted (INC-08a)** | Compared with the A2A Java SDK it wraps (SPEC-INC-08, decision 2): three controllers that pass no caller to the SDK, with the message endpoint at `POST /`, and a chat only executor. Replaced by the SDK |
| A2A Java SDK (`io.github.a2asdk`): `a2a-java-sdk-server-common`, `a2a-java-sdk-client-transport-jsonrpc` | 0.3.3.Final | Keep (pre 1.0) | The A2A project's official SDK (Linux Foundation), like the MCP SDK; the same versions spring-ai-a2a brought. Pre 1.0, so its types stay inside the `a2a` module. Its spec types use Jackson 2, which it brings itself; Armature reads and writes A2A bodies with the SDK's own mapper |
| `com.networknt:json-schema-validator` | 3.0.1 | Keep | Checks capability events against the JSON Schema their manifest declares (SPEC-INC-09, decision 6). Already in the build as the MCP Java SDK's schema validator; declared directly in INC-09a at the version that SDK brings. Apache 2.0, many contributors, Jackson 3 native, releases through 2026. Used only in `capability.EventSchemas` |
| Spring Modulith BOM: `spring-modulith-starter-core`, `-starter-jdbc`, `-starter-test` (test), `spring-modulith-docs` (test) | 2.1.1 | Keep | Vendor; listed Keep in the policy table; added in INC-00c (ADR-0008); `-starter-jdbc` (the event publication registry) in INC-02b |
| jMolecules BOM: `jmolecules-hexagonal-architecture`, `jmolecules-ddd`, `jmolecules-archunit` (test) | 2025.0.2 | Keep | Listed Keep in the policy table; added in INC-00c. Brings ArchUnit 1.4.1 (test) |
| `jackson-databind` (`com.fasterxml`) | Removed | Removed | No longer declared (INC-03b): the agent module moved to Jackson 3 (`tools.jackson`) when its tools moved onto `BoardService`. Annotations stay `com.fasterxml.jackson.annotation`, which Jackson 3 shares. Spring AI may still bring Jackson 2 in transitively; Armature's own code no longer uses it |
| `json-path` | 2.4.0 | **Removed in INC-00c** | Released 2017 and unused in `src/`; `spring-boot-starter-test` brings a managed version |
| `springdoc-openapi-starter-webmvc-ui` | 3.1.1 | Keep | Community project, active (releases monthly in 2026); the 3.1 line is built on Spring Boot 4.1, the version this service uses. Upgraded in INC-01b, which also moved the OpenAPI description to `/openapi` (ADR-0020) |
| `spring-boot-starter-data-jdbc`, `spring-boot-starter-flyway`, `flyway-database-postgresql`, `postgresql` | Boot managed (Flyway 12.4, driver 42.7.11) | Keep | Listed Keep in the policy table (ADR-0003); added in INC-01b. The driver is compile scope because `JsonbConverters` writes its `PGobject` |
| `spring-boot-starter-security-oauth2-authorization-server`, `-oauth2-client`, `-oauth2-resource-server`, `spring-boot-starter-security-test` (test) | Boot managed (Spring Security 7.1.0) | Keep | Listed Keep in the policy table (Spring Security 7, ADR-0011); added in INC-01c. The authorization server ships inside Spring Security 7, so no identity provider is added |
| `spring-boot-testcontainers`, `testcontainers-postgresql`, `testcontainers-junit-jupiter` (test) | Boot managed (Testcontainers 2.0.5) | Keep | Listed Keep in the policy table; added in INC-01b |
| `spring-restdocs-mockmvc` (test) | Boot managed | **Removed in INC-00c** | Unused |
| `spring-boot-maven-plugin`, `maven-surefire-plugin` | Boot managed | Keep | Vendor, foundation (Apache) |
| Maven wrapper | 3.3.2, Maven 3.9.9 | Keep | Apache Software Foundation |

## Angular host (`web/hosts/angular/package.json`)

| Dependency | Declared | Last release | Verdict | Reason |
| --- | --- | --- | --- | --- |
| `@angular/*` (animations, cdk, common, compiler, core, forms, material, platform-browser, platform-browser-dynamic, router) | ^22.1.0 | 2026-09 | Keep | Vendor (Google) |
| `@angular/cli`, `@angular-devkit/build-angular`, `@angular/compiler-cli` (dev) | ^22.1 | 2026-09 | Keep | Vendor (Google) |
| `@jsonforms/core`, `angular`, `angular-material`, `material-renderers` | ^3.8.0 | 2026-08 | Keep | Foundation (Eclipse Foundation) |
| `@modelcontextprotocol/sdk` | ^1.30.0 | 2026-09 | Keep | Official protocol SDK |
| `@modelcontextprotocol/ext-apps` | ^1.7.5 | 2026-09 | Keep (policy table), on watch for 2.x | Official SDK, Keep in the plan's policy table. A 2.0.0 major is out; evaluate it in INC-07 (MCP Apps as gadgets). Since INC-00e also used by `@armature/core` and the React host, at the same range |
| `@swimlane/ngx-charts` | ^25.0.0 | 2026-09 | **Removed in INC-04e** | Lags Angular majors (policy table); replaced by Chart.js custom elements in `@armature/elements` |
| `ace-builds` | ^1.43.2 | 2026-05 | Keep | Active, three maintainers |
| `ace-editor-builds` | ^1.2.4 | n/a | **Removed in INC-00b** | Stale duplicate of `ace-builds`; not imported anywhere |
| `gsap` | ^3.15.0 | 2026-04 | Keep | Vendor (Webflow) |
| `marked` | ^18.0.7 | 2026-09 | Keep | Listed Keep in the policy table |
| `rxjs` | ^7.8.2 | 2026-08 | Keep | Active; required by Angular |
| `tslib` | ^2.3.0 | 2026-06 | Keep | Vendor (Microsoft) |
| `zone.js` | ~0.15.0 | 2026-09 | Watch | Vendor (Google), but Angular is moving to zoneless change detection; decide when the host moves onto `@armature/elements` (INC-04) |
| `typescript` (dev) | ~6.0.3 | 2026-09 | Watch | Vendor (Microsoft); 7.0 is out. Upgrade when Angular supports it |
| `karma`, `karma-chrome-launcher`, `karma-coverage`, `karma-jasmine`, `karma-jasmine-html-reporter` (dev) | ~6.3, ~3.1, ~2.1, ~4.0, ~1.7 | 2023 to 2024 (most) | Retire | Karma is deprecated by its maintainers and Angular's default runner has moved on; most packages have no release in 12 months. Replacing Karma needs a new runner dependency not in the policy table (Angular 22 defaults to Vitest); proposed for INC-04 |
| `jasmine-core`, `@types/jasmine` (dev) | ~3.10 | 2026 | Watch | Active, but pinned three majors behind (current 7.x); retires with Karma |
| `istanbul-lib-instrument` (dev) | ^6.0.3 | 2024-06 | Retire | No release in 12 months; only needed by the Karma coverage setup, so it retires with Karma |
| `@types/node` (dev) | ^24.19.0 | 2026-09 | Keep | Moved from ^12 to ^24 in INC-00c to match CI's Node 24 |
| `@types/d3` (dev) | ^7.1.0 | 2025-08 | **Removed in INC-04e** | Only needed for ngx-charts internals; went with it |
| `node-forge` (dev) | >=1.0.0 | n/a | **Removed in INC-00c** | `npm ls` showed nothing depends on it; a leftover security pin |
| `schematics-scss-migrate` (dev) | 1.3.14 | n/a | **Removed in INC-00c** | One off migration tool, unmaintained |

## React host (`web/hosts/react/package.json`)

| Dependency | Declared | Last release | Verdict | Reason |
| --- | --- | --- | --- | --- |
| `react`, `react-dom` | ^19.2.8 | 2026-09 | Keep | Vendor (Meta) |
| `react-router-dom` | ^7.18.3 | 2026-09 | Keep | Vendor (Shopify, Remix team) |
| `@mui/material`, `@mui/icons-material` | ^7.3.11 | 2026-08 | Watch | Vendor (MUI), but two majors behind (current 9.x). Decide when the React host becomes the reference on `@armature/elements` (INC-04) |
| `@mui/x-date-pickers` | ^8.29.3 | 2026-09 | Watch | Vendor (MUI); one major behind; moves with `@mui/material` |
| `@emotion/react`, `@emotion/styled` | ^11.14 | 2026-05 | Keep | Active; required by MUI |
| `@jsonforms/core`, `react`, `material-renderers` | ^3.8.0 | 2026-08 | Keep | Foundation (Eclipse Foundation) |
| `@dnd-kit/core`, `sortable`, `utilities` | ^6.3.1, ^10.0.0, ^3.2.2 | 2023-11 to 2024-12 | Watch | Single maintainer, no release in 12 months: fails the "clearly active" test. Board drag and drop moves into `@armature/elements` in INC-04; do not build on it further |
| `ace-builds` | ^1.44.0 | 2026-05 | Keep | Active, three maintainers |
| `react-ace` | ^15.0.0 | 2026-07 | Watch | Single maintainer; replaced when the markdown editor becomes a shared element |
| `date-fns` | ^4.4.0 | 2026-05 | Keep | Active, large community |
| `dompurify` | ^3.4.14 | 2026-09 | Keep | Vendor (Cure53), security library |
| `@types/dompurify` (dev) | ^3.0.5 | n/a | **Removed in INC-00c** | Deprecated stub: `dompurify` ships its own types |
| `gsap` | ^3.15.0 | 2026-04 | Keep | Vendor (Webflow) |
| `marked` | ^18.0.11 | 2026-09 | Keep | Listed Keep in the policy table |
| `recharts` | ^3.10.1 | 2026-09 | **Removed in INC-04e** | Went with ngx-charts (policy table) |
| `rxjs` | ^7.8.2 | 2026-08 | Keep | Active |
| `zustand` | ^5.0.15 | 2026-08 | Keep | Active, three maintainers |
| `vite`, `@vitejs/plugin-react` (dev) | ^8.2.2, ^6.1.0 | 2026-09 | Keep | Listed Keep in the policy table |
| `typescript` (dev) | ~6.0.2 | 2026-09 | Watch | As for the Angular host |
| `@types/react`, `@types/react-dom`, `@types/node` (dev) | ^19, ^24 | 2026-09 | Keep | DefinitelyTyped (Microsoft backed) |
| `oxlint` (dev) | ^1.79.0 | 2026-09 | Keep | Vendor (VoidZero) |
| `@modelcontextprotocol/sdk` | ^1.30.0 | 2026-09 | Keep | Added in INC-00e for the assistant's MCP Apps; same range as the Angular host |
| `@modelcontextprotocol/ext-apps` | ^1.7.5 | 2026-09 | Keep (policy table), on watch for 2.x | Added in INC-00e; as for the Angular host |
| `@armature/core` | `file:../../packages/core` | n/a | Keep | This repository's own package, installed as a packed copy (`install-links` in `.npmrc`) since INC-00e |

## Web core (`web/packages/core/package.json`)

| Dependency | Declared | Verdict | Reason |
| --- | --- | --- | --- |
| `typescript` (dev) | ~6.0.3 | Watch | As for the hosts; same version line |
| `@types/node` (dev) | ^24.13.3 | Keep | DefinitelyTyped; needed for `node:test` and `node:assert` in tests |
| `@modelcontextprotocol/sdk` (peer, and dev for build and tests) | ^1.30.0 | Keep | Added in INC-00e: types for the MCP Apps loader. A peer dependency so each host's own copy is used and bundled once |
| `@modelcontextprotocol/ext-apps` (peer, and dev) | ^1.7.5 | Keep (policy table), on watch for 2.x | Added in INC-00e: `AppBridge` for mounting MCP Apps; a peer for the same reason |
| `xstate` | ^5.33.5 | Keep (policy table) | Added in INC-01d1: the *sync* machine. Vendor maintained by Stately; a release this month. A plain dependency, because the hosts use it only through core until their own machines arrive |

Tests use Node's built in `node:test` runner, so core adds no test framework.

## Host conformance suite (`web/conformance/package.json`)

Added in INC-00d. Playwright moved here from the React host's dev dependencies.

| Dependency | Declared | Verdict | Reason |
| --- | --- | --- | --- |
| `@playwright/test` (dev) | ^1.62.1 | Keep | Vendor (Microsoft); listed Keep in the policy table |
| `typescript` (dev) | ~6.0.3 | Watch | As for the hosts; type checks the suite only |
| `@types/node` (dev) | ^24.19.1 | Keep | DefinitelyTyped |

## User guide (`docs/site/package.json`)

Added in INC-01d5: Docusaurus builds `docs/help` into the user guide (ADR-0014).

| Dependency | Declared | Verdict | Reason |
| --- | --- | --- | --- |
| `@docusaurus/core`, `@docusaurus/preset-classic` | 3.10.2 | Keep (policy table) | Meta maintained; pinned to one version, as Docusaurus asks, so its packages move together |
| `react`, `react-dom` | ^19.2.0 | Keep | As for the React host; Docusaurus renders with React |
| `@mdx-js/react` | ^3.1.0 | Keep | The MDX project's React binding, which Docusaurus requires; MDX pages can show live gadgets later |
| `clsx`, `prism-react-renderer` | ^2.1.1, ^2.4.1 | Keep | Small, widely used, required by the classic theme and its code highlighting |

## Build and CI tools

| Tool | Version | Verdict | Reason |
| --- | --- | --- | --- |
| PlantUML (with its bundled C4-PlantUML library) | 1.2026.8, checksum pinned in `docs/architecture/plantuml.sh` | Keep | Listed Keep in the policy table; build time only |
| `actions/checkout`, `actions/setup-java`, `actions/setup-node`, `actions/cache`, `actions/upload-artifact` | v4 | Keep | Vendor (GitHub) |
| Temurin JDK | 25 | Keep | Foundation (Eclipse Adoptium) |
| Node.js | 24.x | Keep | Foundation (OpenJS); satisfies Angular 22's engines range |

## Summary of follow ups

| Increment | Action |
| --- | --- |
| INC-00c | Done: removed `json-path`, `spring-restdocs-mockmvc`, `schematics-scss-migrate`, `node-forge`, `@types/dompurify`; aligned `@types/node`. Karma replacement moved to INC-04 |
| INC-00d | Done: moved Playwright from the React host to `web/conformance` (as `@playwright/test`); added `actions/upload-artifact` for failed conformance reports |
| INC-00e | Done: added the MCP SDKs to `@armature/core` (peer) and the React host at the Angular host's ranges; no new dependency outside the policy table |
| INC-01a | Done: no dependency added (TMF 630 querying, both PATCH formats, and the problem factory are written in house); Jackson 3 chosen for new code |
| INC-01b | Done: springdoc upgraded to 3.1.1; PostgreSQL driver, Spring Data JDBC, Flyway, and Testcontainers added (all Keep) |
| INC-01c | Done: the Spring Security 7 starters (authorization server, OAuth2 client, resource server, test) added (all Keep) |
| INC-03 | Done in INC-03b: the agent module is on Jackson 3 and `com.fasterxml.jackson.core:jackson-databind` is no longer declared |
| INC-04 | Done in INC-04e: ngx-charts, `@types/d3`, and Recharts removed; `@armature/elements` added with Lit and Chart.js (both Keep). Still open, carried to INC-06 when the board and gadget host move onto elements: replace Karma (needs a runner in the policy table), decide on MUI majors, `@dnd-kit`, `react-ace`, and zone.js, restore the Angular `initial` budget to 2 MB, and name a markdown sanitizer for the text gadget |
| INC-07 | Evaluate `@modelcontextprotocol/ext-apps` 2.x |
| INC-08 | Done in INC-08a: `spring-ai-a2a` compared with the A2A Java SDK and replaced by it (SPEC-INC-08, decision 2) |
| INC-09 | `com.networknt:json-schema-validator` declared directly (it was transitive through the MCP SDK) for capability event schemas (INC-09a) |
