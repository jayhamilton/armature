# Penetration test, December 2026

The doors other people and systems use (REST, MCP, A2A, and the webhooks services send) attacked on purpose
(SPEC-INC-10, 10c). **Only Armature running in the test itself was attacked**, on a random local port or through the
application's own filters; no hosted system was touched. Every case is an automated test, so it runs in every build
and a regression fails the build.

New tests: `RestPenetrationTest`, `McpPenetrationTest`, `A2aPenetrationTest` (package `security`), and
`RowLevelSecurityTest` (10b). Cases already covered by earlier tests are listed with the test that covers them.

## Findings, and what was done

| # | Finding | Severity | Outcome |
| --- | --- | --- | --- |
| F1 | **Anyone, signed in or not, could create, change, or delete the platform's data source endpoints** (`/api/endpoints`). Every organization's gadgets read through them, so one anonymous request could break every board or point a gadget at another allowed host | High | **Fixed:** changing an endpoint needs `capability:manage`; reading stays open, as the hosts read them before sign in. Since INC-14c an endpoint belongs to one organization, so its Org Admin may change it too, and nobody else's |
| F2 | **A change riding on the session cookie needed no CSRF token** on `/hub`, `/digest`, `/pinnedAnswer`, `/answer`, `/notificationPreference`, `/capability`, `/auditEvent`, and `/api/endpoints`: only the paths listed for sign in were protected, and these asked for a person in the controller instead | Medium | **Fixed:** the paths join the signed in list (the endpoints join the CSRF list); a session change without the token is `not-permitted` |
| F3 | A refusal on those same paths was a 401 without `WWW-Authenticate`, so a client was not told how to get a token (RFC 9110, RFC 9728) | Low | **Fixed** by F2's change: the request rules now refuse them, with the header |
| F4 | Any signed in person could subscribe at `/hub` and send their organization's events out (INC-09's open item) | Medium | **Fixed:** the new permission `hub:subscribe` (Org Admin, Platform Admin), migration V15 |
| F5 | The Register button showed to people who may not register (INC-06's open item) | Low | **Fixed:** the capability list offers `arm:register` in its `Link` header only to those with `capability:manage`; both hosts show the form only then |
| F6 | No `Referrer-Policy` and no `Content-Security-Policy` on API answers | Low | **Fixed:** `Referrer-Policy: no-referrer` everywhere; `Content-Security-Policy: default-src 'none'; frame-ancestors 'none'; sandbox` on every JSON answer |
| F7 | An MCP session is identified by its id alone: someone with a token who learned another person's session id could post into that session. The request acts as the poster (never as the session's owner) and its answer goes to the owner's stream | Low | **Stays,** with the reason: the id is a random UUID sent only on the owner's stream, and Spring AI's SSE transport gives no hook at session creation to record its owner. The move to MCP's Streamable HTTP transport is the place to bind a session to its person. A request with no token is refused, and an id never issued is 404 |
| F8 | No lockout or slowdown after repeated failed sign ins | Medium | **Stays** for the deployment: the issuer is Spring Authorization Server's form login, and a gateway or WAF in front of it is the usual place for rate limits. Every failed sign in is now in the audit trail (10a), so repeated guessing is visible |
| F9 | `/demo/**` (the mock services and their scenario controls) answers anyone | Info | **Stays:** demo only, off with `ARMATURE_DEMO_ENABLED=false`, as the README and properties already say for anything real |

## Every case

### REST

| Attack | Expected | Test |
| --- | --- | --- |
| Read each of 15 protected resources with no credentials | 401 problem with `WWW-Authenticate` | `RestPenetrationTest.nobodySignedInReadsNoProtectedResource` |
| `POST /a2a`, `POST /capability`, `POST` and (since INC-14a) `GET /api/endpoints` with no credentials | 401 | same |
| A token with `alg: none`; signed by another key; expired; for another audience; from another issuer | 401 each; the same claims properly signed are taken | `aForgedExpiredOrMisdirectedTokenIsRefused` |
| Another organization reads, changes, deletes, publishes, or streams a board by its id | 404, never 403, and the title never shown | `anotherOrganizationsResourcesAreNotFoundAndNeverShown`; `TenantIsolationApiTest` |
| `state`, `version`, `href`, organization, and owner set by the client on create | Ignored: `DRAFT`, version 1, its own href, still Default's and Alice's | `fieldsAClientMustNotSetAreIgnoredOrRefused`; `TenantIsolationApiTest.ownerAndOrganizationCannotBePatched` |
| SQL fragments, prototype names, negative or huge paging, NUL bytes, deep `fields` in a query | Below 500, never SQL or a class name in the answer | `queriesThatLookLikeInjectionAreProblemsNotErrors` |
| Climb out of `/help` with encoded `..`, `..;`, and backslashes | 400 or 404, never a file's contents | `pathsThatClimbOutOfHelpAreRefused` |
| Malformed JSON, the wrong JSON shape, XML, a 5,000 character id | 4xx problem, no stack trace or class names | `problemsNeverCarryInternals` |
| Response headers | `nosniff`, `DENY`, `no-store`, `no-referrer`, a locked down CSP | `responsesCarryTheSecurityHeaders` |
| `/actuator/env`, `beans`, `configprops`, `heapdump`, `loggers`, `mappings` | Not exposed | `theManagementEndpointsShowOnlyHealthAndInfo` |
| A session change with no CSRF token, on eight resources | 403 | `aChangeRidingOnTheSessionCookieNeedsTheCsrfToken`; `BrowserSignInTest` for the token's happy path |
| Change endpoints without `org:manage` or `capability:manage`; subscribe at `/hub` without `hub:subscribe` | 403 | `platformAndOrganizationWideChangesNeedTheirPermission` |
| Change another organization's endpoint, as its administrator (INC-14c) | 404 | same |
| Approve a metadata, loopback, or private address as a host for endpoints (INC-14c) | 400 | same |
| A hub callback at a cloud metadata address, the database port, `file:`, IPv6 loopback, a DNS name for loopback | 400 | same |
| The issuer sending the browser to an address it does not know | 400 | `BrowserSignInTest.theIssuerSendsTheBrowserBackOnlyToTheWebHostsItKnows` |
| Plain SQL for another organization's rows, as the application's own role | No rows; inserts refused; the audit trail cannot be changed | `RowLevelSecurityTest` (10b) |

### MCP

| Attack | Expected | Test |
| --- | --- | --- |
| Connect with no token | 401 with `resource_metadata` | `McpAuthorizationTest.withoutATokenTheClientIsToldWhereToGetOne` |
| Another organization's token follows a board's `href` with `navigate_boards`, and proposes over it with `compose_board` | The board is not shown | `McpPenetrationTest.anotherOrganizationsBoardIsNotReachedByFollowingItsHref`; `McpAuthorizationTest.withATokenTheToolsActAsThatPerson` |
| Change a gadget with `update_gadget` from outside the chat, or on a board the person may not change (INC-15a) | Only a proposal; refused | `AgentToolsTest.anOutsideAgentOnlyProposesAndNobodyWritesWhereTheyMayNot` |
| Have the assistant put a picture or an embedded page in a gadget, whose address would carry a board's data out (INC-15a) | Refused | `AgentToolsTest.theAssistantAddsNoPicturesOrEmbeds` |
| Post into an open session with no token; post to a session id never issued | 401; 404 | `McpPenetrationTest.aSessionIsReachedOnlyWithATokenAndItsUnguessableId` |

### A2A

| Attack | Expected | Test |
| --- | --- | --- |
| No token; a peer's own client credentials token; a person's own token | 401; 401; `delegation-required` | `A2aPeerAgentTest.callersThatAreNotAPeerActingForAPersonAreRefused`, `aPersonsOwnTokenIsDelegationRequired`; `A2aAgentTest.theEndpointNeedsAToken` |
| A peer asking the issuer for a scope it was not registered for | `invalid_scope` | `A2aPeerAgentTest.theIssuerGrantsAPeerNoScopeItWasNotRegisteredFor` |
| A peer without `board:edit` applying a board | The task fails with `not-permitted` | `A2aPeerAgentTest.aPeerWithoutBoardEditMayProposeButNotApply` |
| Read another person's task by id | JSON-RPC error | `A2aAgentTest.aTaskIsOnlyTheCallersOwn` |
| Cancel another person's task by id | JSON-RPC error | `A2aPenetrationTest.onePersonsPeerCannotCancelAnothersTask` |
| A peer acting for Carol (Globex) summarizes or recomposes a Default board | The task fails with `resource-not-found`, nothing shown | `A2aPenetrationTest.aPeerActingForCarolCannotReachDefaultsBoard` |
| Malformed JSON-RPC, an unsupported method, missing params | JSON-RPC errors | `A2aAgentTest.protocolFaultsAreJsonRpcErrors` |

### Webhooks from services

| Attack | Expected | Test |
| --- | --- | --- |
| Unsigned; signed with another secret; ten minutes old; to a capability with no hub | `webhook-signature-invalid` | `CapabilityWebhooksTest.anUnsignedOrForgedCallIsRefused` |
| The same delivery sent twice | Taken once | `CapabilityWebhooksTest.aSignedDeclaredEventIsTakenOnceAndMarksTheEndpointChanged` |
| An undeclared type; an event that misses its schema | `invalid-request` | `CapabilityWebhooksTest.anUndeclaredTypeOrAnEventThatMissesItsSchemaIsRefused` |

## Not tested

- **Denial of service** (floods, very large bodies, slow clients): a deployment's gateway and the servlet container's
  limits; not something to prove in a unit build.
- **The web hosts' own code** (cross site scripting in gadgets): MCP App gadgets run in the INC-07 sandbox, whose
  conformance tests cover message validation; the built in gadgets render with Lit's escaping. No dedicated XSS
  campaign was run.
- **Dependencies' known vulnerabilities:** no scanner is in the build; GitHub's Dependabot on the repository is the
  usual place, and turning it on is the owner's call.
