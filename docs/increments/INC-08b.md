# INC-08b: Peers act for a person

Spec: [`.work/specs/SPEC-INC-08.md`](../../.work/specs/SPEC-INC-08.md), the INC-08b section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/08b-peer-delegation`, from 08a
(PR #52).

## 1. Goal and vision link

08a let anyone signed in ask Armature's agent for a board. This part makes the agent what the plan describes: a peer
agent proves who it is with client credentials, acts for a named person through a token the person's own sign in
made possible, and can never do more than that person, nor more than the scopes Armature's issuer granted it. It
closes the plan's measure: a test peer agent gets a billing board for a customer, and callers who are not a peer
acting for a person are refused. Serves **deliver anywhere**, safely.

## 2. What was built

| Piece | Contents |
| --- | --- |
| Issuer | The demo peer client `armature-peer-demo` (secret, `client_credentials` and token exchange, scopes `agent:compose board:read board:edit answer:pin`); a token exchanged with an actor token carries `act: { sub: <peer> }` |
| Identity | `PeerAgent` (client id and the permissions its scopes name); `Actor.peer` and `actingThrough`; `Principals` reads `act` and `scope`; `ActingAs` carries the peer to other threads; `AccessRule.PeerGrantRule` in the policy's tree; `AccessPolicy.peerGrants` for a step with no resource yet |
| `/a2a` | Refuses a token with no peer (`delegation-required`, 403, new problem with its help page); each skill names the scopes it needs, and the executor fails the task with `not-permitted` when the peer lacks one (`compose-board`: `agent:compose`, and `board:edit` with `apply`; `answer-with-gadget`: `answer:pin`; `summarize-board`: `board:read`); a task belongs to the person and the peer together |
| Agent card | `securitySchemes.armature`: OAuth 2, the client credentials flow at the issuer's token endpoint with the four scopes, and the exchange in its description; `security` overall and on each skill |
| Walkthrough | `backend/http/a2a.http`: the card, Bob's sign in, the peer's own token, the exchange (and a refused scope), propose, apply, read the board, summarize, read a task, and the two refusals; `HttpFileTest` replays it |
| Docs | ADR-0031 *A2A peers act for a person*; sequence *A2A board request*; `docs/security/README.md` *Agents acting for a person* and the `/a2a` row |

## 3. Diagrams changed

`docs/architecture/sequences/a2a-board-request.svg` (new). No module dependency changed.

## 4. Decisions

Spec decision 5 is carried out, as ADR-0031. One amendment: the authorization matrix stays a matrix of people. A
peer only ever takes permissions away, so its effect is tested rule by rule in `AccessPolicyTest` rather than as a
column of the generated page.

Worth revisiting first: **any token from Armature's issuer with an `act` claim counts as a peer**, with no separate
list of peers. The issuer writes `act` only for a token exchange, and only clients registered with that grant can
make one, so the client registry is the list; a peer that should stop is removed there.

## 5. Evidence

`A2aPeerAgentTest` (real port): the peer reads the card with the SDK's card resolver, gets its own token and
exchanges Bob's device flow token at the token endpoint over HTTP, sends `compose-board` through the SDK's
`JSONRPCTransport`, and gets a completed task whose board artifact it then reads at the board's href with the same
token, owned by Bob. A peer granted only `agent:compose` may propose, and its apply fails with `not-permitted`. The
issuer refuses a scope the peer was not registered for. No token and the peer's own token are refused with 401,
Bob's own token with 403 `delegation-required`. `AccessPolicyTest` shows a peer capped by its grant and by the
person; `A2aAgentTest` now calls with delegated tokens; `HttpFileTest` replays the walkthrough. The whole backend
suite passes locally apart from the known canvas step.

## 6. Not done and why

- **Peers registered elsewhere:** only clients of Armature's own issuer can act for a person; another issuer's
  tokens wait for the production identity provider (an open question in the plan).
- **Scopes are whole permissions,** not one board; narrowing them needs resource indicators or a consent screen.
- **No consent screen for the exchange:** the person's consent is their token, given to the peer's app when they
  signed in there.

## 7. Next part's entry criteria

08c (requests in words) starts from this merge with every check green.
