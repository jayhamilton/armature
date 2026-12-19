# SPEC-INC-01b: Board resources, part 2 (PostgreSQL, ETag and If-Match)

Status: **approved by the owner on 2026-12-19**, with the four recommended decisions below. Built
on the same day; the amendments made during the build are listed at the end.
Branch: `inc/01b-board-persistence`, from `main` at `cb3b920` (INC-01a merged, PR #10).

## Goal

Make boards durable and safe to edit from two places at once. After this increment a board
survives a backend restart when the `postgres` profile is on, and a client that edits a board
from a stale copy is refused with a `412` problem instead of silently overwriting someone else's
change. A client that forgets to say which copy it edited is refused with a `428` problem.

## Vision outcome served

**Deliver anywhere.** 01a gave a board an `href`; 01b makes that `href` keep pointing at the same
board tomorrow, and makes it safe for a laptop and a phone (or a person and an agent) to edit it
together. The local first sync in 01d is built on exactly these two things: a durable store and a
version a client can send back.

## Demo at the end

Restart the backend on the `postgres` profile and the board is still there. Send a PATCH with an
old `If-Match` and get `412 board-version-conflict` with a help link; send one with no `If-Match`
and get `428 precondition-required`. Both are steps in the `.http` walkthrough.

## Entry criteria (status)

- `inc/01a-board-resources` merged (done, PR #10, `cb3b920`).
- The 01a size question: settled by merging the pull request as one (taken as "accept as is").
- CI green on GitHub for backend, docs, both hosts, and conformance: **to confirm**. This session
  could not read the Actions results; the owner or the next session checks before the build.
- **Owner decision needed:** the springdoc path (`/v3/api-docs`), see Decision 1.

## Scope

### 1. Optimistic concurrency in the domain and both adapters

- `BoardRepository.save(Board)` becomes a compare and set: a board with `version` 1 is inserted;
  any other board replaces the stored one only if the stored `version` is exactly one lower.
  Otherwise the adapter throws `BoardVersionConflictException` (new, in `board`). This closes the
  read, change, save race inside `BoardService.change` as well as the one between clients.
- `BoardService` methods that change a board take the version the client last saw
  (`expectedVersion`, from `If-Match`) and refuse with `BoardVersionConflictException` before
  applying the change when it differs from the stored version.
- `InMemoryBoardRepository` implements the compare and set (it is already `synchronized`).
- `BoardRepositoryContract` gains tests for: insert of version 1, update from N to N+1, a stale
  save refused, a save that skips a version refused, a second insert of the same id refused, and
  `findAll` oldest first when two boards share a `creationDate` (insertion order breaks the tie).

### 2. PostgreSQL adapter through Spring Data JDBC (ADR-0003)

- Flyway migration `V1__boards.sql`: tables `board` (relational columns for `id`, `title`,
  `description`, `icon`, `content_width`, `state`, `version`, `creation_date`, `last_update`, and
  an identity column for insertion order), `board_row` (`board_id`, `position`, `id`, `layout`), and
  `gadget_instance` (`board_id`, `id`, `type`, `title`, `row_id`, `column_index`, `order_index`,
  `properties JSONB`), with foreign keys and a unique index on `gadget_instance.id`.
- `board/internal/jdbc/`: persistence records (`BoardRecord`, `BoardRowRecord`,
  `GadgetInstanceRecord`) mapped with Spring Data JDBC, a Spring Data `CrudRepository` over
  `BoardRecord`, and `JdbcBoardRepository` (the `@SecondaryAdapter`) that maps between the domain
  `Board` and the records. `@Version` on `BoardRecord` gives the compare and set (see Decision 2).
- `PropertiesJsonbConverter` (reading and writing converters for `Map<String, Object>` to and from
  JSONB, using the Jackson 3 `ObjectMapper` the app already has): the plan's named Adapter example,
  with `@DesignPattern(ADAPTER)` and a short section added to `docs/patterns/adapter.md`.
- Selection by profile: the in memory adapter stays the default (zero setup demo); the `postgres`
  profile turns on the JDBC adapter, the datasource, and Flyway. Without the profile, no datasource
  is configured and Flyway does not run.
- Filtering, sorting, and paging keep running in `QueryEngine` over loaded boards; pushing TMF 630
  filters down to SQL is out of scope (see below).

### 3. ETag and If-Match on the board resources

- Every single board, row, and gadget instance response carries `ETag: "<board version>"` (a
  strong ETag). Rows and gadget instances live inside the board aggregate, so their ETag is their
  board's version (Decision 3).
- `PATCH` on `/board/{id}`, `/board/{id}/row/{rowId}`, and `/gadgetInstance/{id}` requires
  `If-Match`. Missing: `428 precondition-required`. Not matching: `412 board-version-conflict`,
  whose `detail` names the current version and whose `_links` include `current` (the resource to
  reload). `If-Match: *` is accepted and means "whatever is there".
- `DELETE` and the `POST`s that change a board (add a row, add a gadget instance) honor `If-Match`
  when it is sent and do not require it (Decision 4).
- Two new problem types through `armature-add-problem-type`: `board-version-conflict` (412,
  `ARM-BOARD-412-VERSION-CONFLICT`) and `precondition-required` (428,
  `ARM-REQ-428-PRECONDITION-REQUIRED`), each with its help page and a producing test.
- `docs/api/tmf630-conformance.md` gains rows for ETag and If-Match; `board-resources.http` gains
  the conflict and missing precondition requests (and sends `If-Match` on every existing PATCH).

### 4. Running PostgreSQL locally and in tests

- `backend/compose.yaml`: one `postgres` service (official image, pinned major), named volume,
  `pg_isready` healthcheck. `backend/README.md` explains `docker compose up -d` and
  `./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres`.
- Tests: `JdbcBoardRepositoryTest extends BoardRepositoryContract` and one end to end web test on
  the `postgres` profile, both on Testcontainers' PostgreSQL module with `@ServiceConnection`.
  They are tagged `postgres` and skip themselves when no Docker is available
  (`@Testcontainers(disabledWithoutDocker = true)`), so the Windows CI job (no Linux containers)
  still passes and Linux CI runs them. The report states which platform ran them.

### 5. springdoc on the Boot 4 line

- Upgrade `springdoc-openapi-starter-webmvc-ui` from 2.8.6 to the release line that supports
  Spring Boot 4, and apply the owner's path decision (Decision 1) to `application.properties`,
  `backend/README.md`, and `ApiPathTest`.

### 6. Documentation

- ADR-0021: optimistic concurrency with the board version as a strong ETag and `If-Match`
  required on PATCH (Accepted on approval of this spec).
- `c4/container-current.puml`: a PostgreSQL container used by armature-ms on the `postgres`
  profile.
- New sequence `sequences/board-version-conflict.puml`: two clients read version 4, one saves
  version 5, the other's PATCH gets the 412 problem and follows `current`.
- Module diagrams regenerated by `ModuleDocumentationTest`; dependency audit updated (springdoc,
  Flyway, Testcontainers, PostgreSQL driver, all already allowed by ADR-0005).
- Report `docs/increments/INC-01b.md`.

## Out of scope (and where it goes)

- TMF 630 filters, sort, and paging as SQL and JSONB path queries with GIN indexes: a later
  increment once board counts make in memory filtering matter (the contract suite keeps the two
  adapters honest either way).
- Spring Modulith's JDBC event publication registry: INC-02, with the first domain events.
- Identity, tenants, sharing, and `AccessPolicy`: INC-01c.
- The UI sending `If-Match`, IndexedDB, and sync: INC-01d. Until then both hosts keep using
  `localStorage` and do not call these resources, so nothing in the hosts changes.
- The user guide site and public `type` URIs: INC-01d.

## Files and modules touched

| Area | Files |
| --- | --- |
| Backend, board | `BoardRepository` (contract wording), `BoardService` (expected version), `BoardVersionConflictException`, the three controllers (ETag, If-Match), `internal/InMemoryBoardRepository`, new `internal/jdbc/*` |
| Backend, problem | `ProblemType` (two entries), `PreconditionRequiredException` |
| Backend, build | `pom.xml` (Spring Data JDBC starter, Flyway core and PostgreSQL module, PostgreSQL driver, Testcontainers PostgreSQL and JUnit, springdoc upgrade), `application.properties`, new `application-postgres.properties`, `src/main/resources/db/migration/V1__boards.sql`, `compose.yaml` |
| Backend, tests | `BoardRepositoryContract` (new cases), `JdbcBoardRepositoryTest`, `BoardConcurrencyApiTest`, `PostgresBoardApiTest`, `ProblemCatalogTest` coverage of the two types, `ApiPathTest` |
| HTTP | `backend/http/board-resources.http` |
| CI | `.github/workflows/backend.yml` only if Testcontainers needs a setting on Linux runners |
| Docs | `docs/help/problems/{board-version-conflict,precondition-required}.md`, ADR-0021, `docs/api/tmf630-conformance.md`, `docs/patterns/adapter.md`, C4 container view, new sequence, module diagrams, dependency audit, `backend/README.md` |
| Report | `docs/increments/INC-01b.md` |

## Tests and checks that gate completion

- `cd backend && ./mvnw -q test` passes, including `ModularityTest`, `PatternCatalogTest`,
  `ProblemCatalogTest`, `ApiPathTest`, `HttpFileTest`, and the ArchUnit rules.
- Both adapters pass `BoardRepositoryContract`; the PostgreSQL run happens on a machine with
  Docker (Linux CI at least) and its result is in the report.
- Every ETag and If-Match rule in the conformance table has a test; both new problem types are
  produced by a test.
- A restart test on the `postgres` profile: a board saved through the API is read back after the
  application context restarts against the same database.
- Both hosts still build and pass their conformance suites (they should be untouched).
- Docs workflow: diagrams up to date.

## Size estimate

About 700 lines of production Java and SQL, 700 of tests, and 400 of docs and help pages. That is
inside the guardrail if tests are counted separately, and about at it if they are not. If the build
runs clearly past 2,000 lines, I stop and propose splitting the springdoc upgrade into its own pull
request rather than trimming tests.

## Decisions for the owner

1. **springdoc path.** Keep `/v3/api-docs` (springdoc's default; the `v3` is the OpenAPI version,
   not Armature's), or move it to `/openapi` and `/openapi.yaml` so `ApiPathTest` can check every
   mapping with no exception. **Recommended: move to `/openapi`**, because "no version in any path"
   then holds without a footnote.
2. **How boards map to tables.** Separate persistence records in `board/internal/jdbc` mapped to
   and from the domain `Board`, or Spring Data annotations on the domain records themselves.
   **Recommended: separate records**, so the domain stays free of persistence annotations, the
   mapping is visible for teaching, and Spring Data JDBC's own `@Version` (which counts saves) never
   competes with the domain's `version` (which counts changes).
3. **ETag for rows and gadget instances.** Their board's version (one counter per aggregate), or a
   version per row and per gadget instance. **Recommended: the board's version**, because the board
   is the unit that saves and conflicts; the cost is that editing one gadget makes another
   client's copy of a different gadget on the same board stale, which 01d's sync can merge.
4. **If-Match beyond PATCH.** Required only on PATCH (as the plan says) and honored when sent on
   DELETE and the POSTs that change a board, or required everywhere a board changes.
   **Recommended: required on PATCH, honored elsewhere**, which matches the plan and keeps simple
   clients (curl, the `.http` file) working for creates and deletes.

## Amendments made during the build (2026-12-19, for review)

Recorded here so the spec matches what was built; each is listed in the report.

1. **Remediation links on problems.** `ProblemException` and `ProblemBuilder` take links besides
   `help`, so the conflict problem can carry `_links.current`. The plan schedules remediation
   links for INC-02; this adds only the mechanism and the one link 01b needs.
2. **Reading a state back by name.** `BoardLifecycle.state(name)` turns a stored state name into
   its state; `BoardLifecycleTest` checks every permitted state is found.
3. **Microsecond clock.** `BoardService` ticks in microseconds, the precision PostgreSQL keeps, so
   a board reads back exactly as it was saved.
4. **`HttpFileTest` resolves response headers** (`{{name.response.headers.ETag}}`, REST Client's
   own syntax), so the walkthrough chains real ETags.
5. **Windows CI leaves out the PostgreSQL tests.** The Windows runners have Docker with Windows
   containers only, so Testcontainers would fail there rather than skip. Those tests carry the tag
   `postgres` and the Windows job runs with `-DexcludedGroups=live-model,postgres`.
6. **`OpenApiDocsTest`** checks `/openapi`, `/openapi.yaml`, Swagger UI's configuration, and that
   `/v3/api-docs` is gone. `ApiPathTest` is unchanged: it checks Armature's own controllers, and
   springdoc's endpoint is not one.
7. **PostgreSQL driver at compile scope,** because the JSONB converter writes its `PGobject`.
