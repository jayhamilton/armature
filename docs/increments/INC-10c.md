# INC-10c: The penetration test

Spec: [`.work/specs/SPEC-INC-10.md`](../../.work/specs/SPEC-INC-10.md), the INC-10c section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/10c-penetration-test`, from main after
10b (PR #63).

## 1. Goal and vision link

The third part of production shape: the doors other people and systems use have been attacked on purpose, and hold.
Armature now speaks REST to hosts, MCP to assistants, A2A to other organizations' agents, and webhooks to services;
each is a way in. Serves **the argument**: consolidating services behind one platform is only safe if that platform is
harder to get into than the portals it replaces.

## 2. What was built

| Piece | What it does |
| --- | --- |
| `RestPenetrationTest` | Twelve attacks on a real port: no credentials on 15 resources, forged and misdirected tokens, another tenant by id, mass assignment, injection shaped queries, path traversal in help, internals in problems, security headers, management endpoints, CSRF on a session, permissions on platform and organization wide changes, SSRF through a hub callback |
| `McpPenetrationTest` | Another tenant following a board's `href` through the MCP tools; posting into a session with no token or a made up id |
| `A2aPenetrationTest` | A peer acting for Globex's Carol reaching a Default board; one person's peer cancelling another's task |
| Fixes | Six findings fixed (below) |
| [`docs/security/penetration-test.md`](../security/penetration-test.md) | Every case, what came back, and the test that proves it, including those earlier tests already covered; the findings with their severity and outcome |

**Findings fixed:**

1. **The platform's data source endpoints could be changed by anyone, signed in or not** (High). Changing one now
   needs `capability:manage`; reading stays open for the hosts.
2. **A change with the session cookie needed no CSRF token** on eight resources that asked for a person in the
   controller rather than in the request rules (Medium). They join the request rules.
3. **Their refusals lacked `WWW-Authenticate`** (Low), fixed by the same change.
4. **Anyone signed in could subscribe at `/hub`** (Medium, INC-09's open item): the permission `hub:subscribe` (Org
   Admin, Platform Admin), migration V15.
5. **The Register button showed to people who may not register** (Low, INC-06's open item): the capability list
   offers `arm:register` in its `Link` header only to those with `capability:manage`; `CapabilityClient.catalog()` in
   `@armature/core` reads it, and both hosts show the form only then.
6. **No `Referrer-Policy` or content security policy on API answers** (Low): `no-referrer` everywhere, and JSON answers
   may load and frame nothing.

## 3. Diagrams changed

The module views: the data source module now uses identity's `AccessPolicy` bean.

## 4. Decisions

- **Every attack is a test.** A finding is fixed with a test that fails without the fix, so the penetration test runs
  in every build rather than once.
- **A collection's link travels in the `Link` header** (RFC 8288): a TMF list is a JSON array with no `_links` of its
  own. The hosts still decide from a link, never a role.
- **Three findings stay** (MCP session ids not bound to their person, no sign in lockout, the demo's open controls),
  each with its reason in the penetration test page.

## 5. Evidence

The three new test classes pass, as do the conformance test *the Capabilities tab offers Register only when the list
offers arm:register* (both hosts), `capability.test.ts` for the `Link` header, and the whole backend suite (tests that
wrote endpoints now do so as Erin, a Capability Admin). The permissions matrix is regenerated with `hub:subscribe`.

## 6. Not done and why

- **MCP sessions bound to their person, sign in lockout:** see the findings that stay.
- **The Endpoints tab** in both hosts still shows its form to everyone; saving now needs `capability:manage` and says
  so with `not-permitted`. The same `Link` header approach would hide it.
- **No denial of service, XSS campaign, or dependency scan:** listed under *Not tested*, with where each belongs.

## 7. Next part's entry criteria

10c merged on green checks. 10d adds the model provider fallback.
