# The audit trail

Who asked Armature for what, for which organization, and whether it was allowed (SPEC-INC-10, 10a). The trail answers
the questions an organization asks after something went wrong: who locked this board, who tried to read the audit
trail, did someone keep guessing Bob's password, what did that peer agent do for Alice.

## What is recorded

| Recorded | Action | Outcome | Recorded by |
| --- | --- | --- | --- |
| Every request that asks for a change (`POST`, `PUT`, `PATCH`, `DELETE`), on any resource | Named from the mapping that answered: `board.create`, `board.update`, `board.lock`, `boardComposition.apply`, `roleAssignment.create`, `capability.create`, `hub.delete`, `pinnedAnswer.create` | `succeeded` (2xx or 3xx), `refused` (401, 403), `failed` (any other 4xx or 5xx) | `AuditedRequests`, as the request ends |
| Every refusal, of any request, including reads | The same naming: `auditEvent.read` refused | `refused` | `AuditedRequests` |
| A request refused before it reached Armature's code because nobody was signed in | `board.request` | `refused` | `SecurityEventAuditor` (Spring Security's authorization denied event) |
| A person signing in with their password | `identity.signed-in` | `succeeded` | `SecurityEventAuditor` |
| A failed sign in, with the name tried | `identity.sign-in-failed` | `refused` | `SecurityEventAuditor` |
| A bearer token or a client's credentials refused | `identity.token-refused`, `identity.client-refused` | `refused` | `SecurityEventAuditor` |
| Every request a peer agent made for a person (`POST /a2a`) | `a2a.request`, with the peer's client id | as above | `AuditedRequests` |

Each entry holds the time, the organization, the person (id and name, or the name tried), the agent acting for them,
the action, the outcome, the resource (`@type` path name and id), and one line of detail: the method, the path, and the
status. **Never recorded:** request bodies, query strings, passwords, tokens, secrets, and the values a person typed.

## What is not recorded, and why

- **Reads that succeed.** They would make the trail orders of magnitude larger, and the question "who looked at this"
  has not been asked of Armature yet. Refused reads are recorded.
- **The assistant's chat, the MCP transport, services' webhooks, and the demo services' controls**, change by change.
  What the assistant proposes is applied through `/boardComposition`, which is recorded; refusals on all of these are
  recorded.
- **Work no person asked for in a request**: a pinned answer refreshing on its own, a digest sent on schedule, a hub
  delivery. Each is already visible on its own resource (`lastRun`, `lastDelivery`, a notification), and the domain
  events are in the event publication registry.
- **A refused CSRF token** (the request rules refuse it before a controller runs, and the event Spring Security
  publishes for it names no person). It still answers `not-permitted`.

## Who may read it

`GET /auditEvent` and `GET /auditEvent/{id}` need `audit:read`: Org Admin and Support Agent read their organization's
trail; Platform Admin reads every organization's, and the entries that belong to none (requests with nobody signed in).
A peer agent may read it only if it was granted `audit:read`, which no demo peer is. Someone without the permission
gets `not-permitted`, and that refusal is itself recorded. The list supports TMF 630 filtering, for example
`?action=board.lock&outcome=succeeded` or `?actor.id=<user id>`, and pages of at most 100.

The trail is **append only**: the API offers no way to add, change, or remove an entry (`POST`, `PATCH`, and `DELETE`
answer 405), and the PostgreSQL adapter only inserts and reads. The API reads an organization's newest 5,000 entries;
older ones stay in the table.

## How long it is kept

In memory (the demo, no database), the newest 10,000 entries, lost on restart. On PostgreSQL, until removed by the
operator: Armature deletes nothing. A deployment chooses its own retention and, if it needs a store an administrator
cannot change, ships the `audit_event` table to one (a SIEM). Both are deployment choices, not Armature's.

## Gaps an operator should know

- An administrator with the database's own credentials can change the table; the trail protects against the
  application's users, not against the database's owner.
- Recording never fails a request: if the store cannot take an entry, the request still succeeds and the failure is
  logged. An operator should alarm on the log line `Could not record audit entry`.
- Row level security (INC-10b) applies to the table: a connection set for one organization sees only its entries.
