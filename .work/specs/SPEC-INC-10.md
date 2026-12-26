# SPEC-INC-10: Production shape and the demo

Status: **decided on 2026-12-26 under [ADR-0025](../../docs/adr/0025-increments-proceed-without-approval.md).**
The decisions below were taken as recommended. Started from `63757ef` (INC-09 complete, PR #61). This is the last
increment in the plan.

The plan's INC-10: "Security hardening (audit trail review, PostgreSQL row level security, a penetration test of REST,
MCP, and A2A); Phase 3 provider fallback with fallback rate metrics; the side by side demo script with one persona and
one question."

Expected outcome (plan): "Measured comparison: time to answer, clicks, distinct UIs learned, and code needed to add a
service (manifest vs portal)." Documentation: final C4 set; demo guide; a blog post draft built from the increment
reports.

## Goal and vision outcome

**The argument** (roadmap row 10: "Side by side: traditional portals vs Armature, measured"). INC-01 to INC-09 built
the parts; INC-10 makes them fit to run for real customers and then shows, with numbers, what the parts add up to.
Production shape means three things: someone can find out afterwards who did what (the audit trail), one tenant's rows
cannot reach another even if a query forgets to ask (row level security), and the doors other systems use (REST, MCP,
A2A) have been attacked on purpose and hold. A model provider that fails must not take the assistant down, and must
not quietly become the default either. Then the demo: one person, one question, four traditional portals against one
Armature board, measured.

## Split (decision 1)

| Part | Scope | Demo |
| --- | --- | --- |
| **10a** | The audit trail: an `audit` module that records who did what (sign ins and failed sign ins, refusals, board lifecycle changes, shares, capability registration and removal, hub subscriptions, pinned answers, and every request a peer agent made for a person); `GET /auditEvent` and `/auditEvent/{id}` for people with `audit:read` in their organization; the root's `arm:audit` link; the review of what is and is not recorded | API test: Alice locks a board, Carol fails to read it, Bob signs in with a wrong password; Dave (Support Agent) reads all three in Default's trail, Carol sees none of them, Bob gets no `arm:audit` link |
| 10b | Row level security: every table that carries an organization gets a PostgreSQL policy on `armature.organization`, set on each connection from the caller; outside a request (jobs, startup) the system sees every tenant | PostgreSQL tests run as a role that is not the tables' owner and not a superuser; a test that asks for another tenant's rows with plain SQL gets none |
| 10c | The penetration test: `security/` tests attack REST, MCP, and A2A on a real port, plus the fixes they call for (the Register button from INC-06, a permission for `/hub`, security headers); `docs/security/penetration-test.md` with every case and its outcome | The suite passes; every finding is either fixed in this part or listed with why it stays |
| 10d | Model provider fallback (MODEL\_INTEGRATION Phase 3): `ModelProvider` port with Ollama, Anthropic, and OpenAI compatible providers; `FallbackChatModel` (Chain of Responsibility) with a metrics Decorator; fallback rate metrics and a health indicator | Tests with fake providers: the first fails, the second answers, the counters show one fallback; a streamed turn falls back before its first token; nothing paid is called |
| 10e | The side by side demo: a `portals` host with the four traditional portals, the demo script with one persona and one question, and a Playwright measurement that runs the persona through both | `web/demo` measurement run in CI writes `docs/demo/measurements.json`: clicks, screens, distinct UIs, time, and lines of code to add a service |
| 10f | Docs and report: final C4 set, demo guide, blog post draft from the increment reports, plan as built, the INC-10 summary | (docs only) |

Each part is one branch and pull request (`inc/10a-audit-trail` and so on), merged on green checks.

## Scope of INC-10a

1. **Module `audit`** (allowed dependencies `answer`, `board`, `capability`, `hub`, `identity`, `patterns`,
   `problem`, `tmf`): `AuditEvent` (`id`, `occurredAt`, `organization` or null for the platform, `actor` (user id,
   display name), `peer` (the agent acting for them, if any), `action` (dotted name, `board.locked`), `outcome`
   (`succeeded`, `refused`, `failed`), `resource` (`@type` and id), `detail` (one line, never a secret, a token, or a
   password)), `AuditTrail` (records), `AuditEventRepository` (JDBC, migration `V13__audit_event.sql`, and in memory,
   the last 10,000).
2. **What is recorded** (`AuditRecorder` listeners, decision 2): Spring Security's authentication success and failure
   events (`identity.signed-in`, `identity.sign-in-failed`, with the user name tried, never the password); access
   denied by `AccessPolicy` (`*.refused`, from Spring Security's authorization denied event for a method check and
   from the `not-permitted` problem); the board lifecycle events; shares made and removed; capability registered,
   disabled, removed; hub subscriptions created and removed; pinned answers made and removed; every A2A task (with the
   peer). Recording never fails the request: a failure to record is logged. **As built:** most of these changes publish
   no event, so `AuditedRequests` records every change and every refusal as the request ends, naming the action from the
   mapping that answered; `SecurityEventAuditor` records sign ins and refusals before a controller (INC-10a report,
   section 4).
3. **Resource** `GET /auditEvent` (TMF paging, newest first, filtering on `action`, `outcome`, `actor.id`, and a
   time window `occurredAt.gt` / `occurredAt.lt`) and `GET /auditEvent/{id}`, each needing `audit:read` in the
   caller's organization (Org Admin, Support Agent) or Platform Admin (every organization and platform events). The
   trail is append only: no `POST`, `PATCH`, or `DELETE`. ~~The root resource gets `arm:audit`~~ **As built:** there is
   no root resource yet, so no `arm:audit` link (listed as not done).
4. **Review:** `docs/security/audit.md`: what is recorded, by whom it may be read, how long it is kept, and the gaps
   (decision 3).

## Scope of INC-10b

1. **Migration `V14__row_level_security.sql`:** `ENABLE` and `FORCE ROW LEVEL SECURITY` on `board`, `board_row`,
   `gadget_instance` (through their board), `board_composition`, `answer`, `pinned_answer`, `hub_subscription`,
   `notification_preference`, `digest`, and `audit_event`; one policy each: the row's organization equals
   `current_setting('armature.organization', true)`, or that setting is `*` (decision 4). An unset or empty setting
   sees nothing.
2. **`TenantDataSource`** (identity module, a Decorator over the `DataSource`): each connection taken from the pool
   sets `armature.organization` with `set_config`: the caller's organization inside a web request with a person; `*`
   for a Platform Admin and for work outside any web request (scheduled jobs, listeners after commit, startup); empty
   for a web request with nobody signed in. Only on the `postgres` profile. **As built:** a person signed in on the
   thread (a request, or `ActingAs` them in a job) decides first; "a web request" is marked by a filter in Armature's
   security chain (`TenantOfThisThread`), since tests bind a mock request to every thread.
3. **Tests run as the application role:** `PostgresTest` starts the container with an init script that makes a
   login role `armature_app` (not a superuser, not the owner, no `BYPASSRLS`) with default privileges on what Flyway
   creates; Flyway runs as the owner, the application as `armature_app`. Every existing PostgreSQL test then runs
   under the policies. `RowLevelSecurityTest` checks the policies directly with SQL as that role.
4. `compose.yaml` creates the same role on a new volume; `application-postgres.properties` documents running as it.
   The default stays the owner (decision 5).

## Scope of INC-10c

1. **The suite** (`src/test/java/.../security/`, tag none, runs in every build): one class per door, each on a real
   port with real tokens.
   - **REST** (`RestPenetrationTest`): no credentials on every protected path; another tenant's board, composition,
     answer, pinned answer, digest, hub subscription, and audit event by id (404, never 403, never the data); a session
     change with no CSRF token; mass assignment (`owner`, `organization`, `id`, `href`, `state`, `version` in a `POST`
     or `PATCH` are ignored or refused); filter and `fields` injection (SQL fragments, unknown fields, deep paths);
     path traversal in `/help`; a problem never carries a stack trace or an exception class; security headers.
   - **MCP** (`McpPenetrationTest`): no token (401 with resource metadata); a token from another tenant following a
     forged `href` to Alice's board; a tool given another person's composition; an expired or wrongly signed token.
   - **A2A** (`A2aPenetrationTest`): no token; a person's token with no peer; a peer's own token; a scope beyond the
     peer's registration; another person's task by id (`tasks/get`, `tasks/cancel`); a peer acting for Carol reading
     Default's board.
   - **Webhooks** (`WebhookPenetrationTest`): a replayed delivery (same id), an old timestamp, a signature for another
     capability, a hub callback at an internal address.
2. **Fixes in this part:** the capability collection offers a `register` link only to those with `capability:manage`,
   and both hosts show Register only with it (INC-06's open item); `/hub` subscriptions need the new permission
   `hub:subscribe`, held by Org Admin and Platform Admin (INC-09's open item, migration `V15__hub_subscribe.sql`);
   security headers (`Content-Security-Policy` for API responses, `X-Content-Type-Options`, `Referrer-Policy`,
   `frame-ancestors`), and anything else the suite finds.
3. `docs/security/penetration-test.md`: each case, what was tried, what came back, and the fix or the reason it stays.
   Only Armature running locally or in CI is attacked, never a hosted system.

## Scope of INC-10d

1. **Port `ModelProvider`** (agent module): `id()`, `chatModel()`, `available()` (configured at all). Providers:
   `ollama` (always configured, the local default), `anthropic` (only with `ANTHROPIC_API_KEY`), `openai` (an OpenAI
   compatible gateway, only with `ARMATURE_MODEL_OPENAI_BASE_URL`). Built by hand from Spring AI's model classes, so
   several can exist at once; `spring.ai.model.chat=none` turns the either/or autoconfiguration off (decision 6).
   **As built:** the provider Spring AI configures heads the chain unchanged, and only the others are built by hand
   from the same properties, so a local run is exactly as before; the OpenAI compatible provider is not built (no
   gateway, and it needs `spring-ai-openai`). The timeout applies only when another provider can be tried.
2. **`FallbackChatModel`** (Chain of Responsibility over `armature.model.chain`, default `ollama`): a call that fails
   or times out (`armature.model.timeout`, 60 s) goes to the next provider; a stream falls back only before its first
   token (after that the error goes to the person, decision 7). It is the one `ChatModel` bean, so `AgentService` and
   the A2A path use it unchanged.
3. **`MeteredModelProvider`** (Decorator): Micrometer counters `armature.model.requests` (tag `provider`, `outcome`)
   and `armature.model.fallbacks` (tag `from`, `to`), a timer per provider, and the health indicator `modelChain`
   that reports `DEGRADED` when the last 100 turns fell back more than 10% (decision 8). ~~`/actuator/metrics` is
   exposed~~ **As built:** the metrics stay unexposed (10c checks the management endpoints); a deployment exposes
   them behind its network. `docs/agent/model-fallback.md` says how to alarm on the rate.
4. Tests with fake `ChatModel`s only. No paid provider is configured by default or called by any test.

## Scope of INC-10e

1. **The portals** (`web/hosts/portals`, plain TypeScript and Vite, decision 9): four separate portals, one per
   service, each with its own sign in screen, navigation, and layout, reading the same mock service APIs Armature
   reads. They stand for the traditional model; each is as small as it can be while still being a portal a customer
   would recognize.
2. **The script** (`docs/demo/script.md`): persona Alice, operations manager at Acme Corp; the question *"Why was my bill
   higher this month, and is it related to last week's fiber outage?"*; the steps in each world.
3. **The measurement** (`web/demo`, Playwright): runs Alice through the four portals and through Armature (ask the
   question, apply the composed board, pin the answer), counting clicks, screens, distinct UIs, and wall time; and
   counts the lines needed to add a service (the Fiber capability's manifest and mock against the Fiber portal's
   page). Writes `docs/demo/measurements.json`; the CI job uploads it. Armature's answer uses a scripted model
   (decision 10), so its time excludes a real model's latency, which the report says.

As built (10e): the persona is Alice, the demo user, so the live demo needs no new account. The measurement lives in
`web/conformance/demo` (it reuses the conformance suite's stubs and fixtures) and runs in its own workflow, *Side by
side demo*; wall time on a CI runner says little about a person, so a person's time is estimated with the keystroke
level model from the counted steps, and the wall time is kept as a check only. Both worlds read the same recorded
service answers (`web/conformance/fixtures/demo`). The answer is applied, not pinned: pinning is one more click in
Armature that the portals have no match for, so leaving it out keeps the comparison fair.

## Scope of INC-10f

Final C4 set (every view checked against the code, the audit and model fallback components added), the demo guide
(`docs/demo/README.md`), the blog post draft (`docs/blog/armature-measured.md`) built from the increment reports, the
plan's INC-10 "as built" line, MODEL\_INTEGRATION Phase 3 status, and the INC-10 summary report.

## Decisions taken

1. **Six parts,** in the plan's order with the demo after the hardening, so the demo runs on the production shape.
2. **What the audit trail records:** security facts (sign in, refusals) and changes that matter to an organization
   (lifecycle, sharing, capabilities, subscriptions, peers), not every read. Reads would grow the trail by orders of
   magnitude and the event publication registry already holds the domain events.
3. **The trail lives in the application's own database,** append only through the API, organization scoped. Shipping it
   to a separate store (a SIEM) is a deployment choice listed as a gap.
4. **One setting, `*` for the system.** Jobs and listeners legitimately cross tenants (digests, refreshes, hub
   deliveries); `*` is set only outside a web request or for a Platform Admin. An empty setting sees nothing, so a
   request with nobody signed in fails closed.
5. **The local default stays the owner role** so an existing volume keeps working; the tests and the production notes
   use `armature_app`. A superuser or the owner without `FORCE` would bypass the policies, which is why `FORCE` is on.
6. **Providers built by hand,** since Spring AI 2.0's chat autoconfigurations are either/or. The OpenAI compatible
   provider uses `spring-ai-openai` (Spring AI, allowed by the dependency policy).
7. **No fallback in the middle of a stream:** the person would see half an answer from one model and the rest from
   another.
8. **The rate alarm is a health indicator,** not a page: `DEGRADED` keeps the service up while saying fallback has
   become the default (MODEL\_INTEGRATION's second trap).
9. **The portals are built here, small and honest:** the comparison is only fair if the portals read the same data and
   are no worse than a typical portal. Plain TypeScript keeps them from borrowing Armature's own components.
10. **A scripted model for the measured run:** Steve's rule of Dec 21 (no tasks that need Ollama tests) and the
    increment's rule against paid models. The clicks, screens, and UIs do not depend on the model; the time with a
    real model is listed as not measured.
