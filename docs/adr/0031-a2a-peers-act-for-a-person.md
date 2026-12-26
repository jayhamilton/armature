# 31. A2A peers act for a person, capped by the scopes Armature's issuer granted them

## Status

Accepted (SPEC-INC-08, decision 5, taken under ADR-0025 on 2026-12-26).

## Context and Problem Statement

INC-08 lets other organizations' agents ask Armature for boards, answers, and summaries over A2A. Everything in
Armature is done as someone: a board belongs to a person in an organization, and the AccessPolicy decides from that
person's roles (ADR-0022, ADR-0024). A peer agent is not that person, and is not trusted with everything the person
may do. How does a request say whom the agent acts for, how does Armature know the person agreed, and how is the
agent kept to less than the person?

## Decision Drivers

- No request may name a person in its body: any peer could then act for anyone.
- The person's consent must be something the person did, not something the peer says.
- The AccessPolicy stays the one place that decides, for links and for method security alike.
- Standard protocols that Armature's own issuer already implements, so no identity provider is added.

## Considered Options

1. A peer authenticates with client credentials and names the person in the message (a claim the peer makes).
2. The person signs in to Armature and pastes a personal token into the peer (the peer then is the person).
3. OAuth 2.0 token exchange (RFC 8693, delegation): the peer proves itself with client credentials, presents the
   person's own token as the subject token and its own as the actor token, and gets a token whose `sub` is the
   person, whose `act.sub` is the peer, and whose `scope` is what the peer asked for and was registered for.

## Decision Outcome

Option 3.

- **The issuer** (Spring Security's, ADR-0011) registers each peer as a confidential client with the client
  credentials and token exchange grants and the scopes it may ever be granted; each scope is one of Armature's
  permission codes (`agent:compose`, `board:read`, `board:edit`, `answer:pin`). A token exchanged with an actor token
  gets `act: { sub: <peer> }` from Armature's token customizer.
- **The resource server** reads `act` and `scope` into `Actor.peer` (`PeerAgent`). `ActingAs` carries it to the
  threads tools and skills run on.
- **The AccessPolicy** gains `PeerGrantRule`: when a peer acts, it must hold the permission too. Every check, in
  method security and in links, is now "the person may, and the peer was granted it".
- **The A2A endpoint** accepts only such a token (`delegation-required` otherwise), and each skill names the scopes it
  needs, which the agent card lists.

### Consequences

- Good: a peer can never do more than the person, nor more than its registration and the exchange allowed, and the
  same rule holds for any future surface that accepts delegated tokens.
- Good: revoking the person's access, or disabling them, stops the peer at once, since the person is resolved again
  on every request.
- Bad: a peer must hold a token the person got from Armature's issuer; peers whose users sign in elsewhere need an
  issuer Armature trusts, which waits for the production identity provider (an open question in the plan).
- Bad: the scopes are coarse (a permission, not a board); narrowing them to one board would need resource indicators
  or a consent screen, neither built yet.

## More Information

SPEC-INC-08 (decision 5), `PeerAgent`, `AccessRule.PeerGrantRule`, `IdentitySecurityConfiguration.armatureClaims`,
`A2aPeerAgentTest`, `backend/http/a2a.http`, RFC 8693 section 4.1 (the `act` claim).
