# INC-08e: The A2A path in the guides, and the INC-08 summary

Spec: [`.work/specs/SPEC-INC-08.md`](../../.work/specs/SPEC-INC-08.md), the INC-08e section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/08e-docs-report`, from 08d (PR #55).

## 1. Goal and vision link

The last part of INC-08 makes the A2A path something another team can follow: the diagrams show Armature among
other agents, the task states a peer sees are drawn from the code, and the guides say how an agent joins Armature
as a capability. Serves **deliver anywhere** and **a manifest, not a portal**.

## 2. What was built

| Piece | Contents |
| --- | --- |
| A2A task states | `ArmatureAgentExecutor.MOVES` lists every move of a task the executor makes; `A2aTaskStatesTest` checks that a finished task never moves again and writes the state diagram from that list |
| Skill | `armature-create-capability` gains *If the service is an A2A agent*: the card, `A2aSkillSource`, the allow list, and what a failed activation means |
| Guides | `AGENTIC_PROTOCOLS.md`, `MODEL_INTEGRATION.md`, and the backend README say what of A2A is built and that the SDK replaced spring-ai-a2a; the help page *The data source did not answer* covers a peer agent; the plan's INC-08 entry gets an "as built" line |

ADR-0031, the sequence *A2A board request*, the security guide, the manifest reference, and the capabilities C4 view
were written with the parts that needed them (08b and 08d).

## 3. Diagrams changed

The system context now shows peer agents both ways: an agent acting for a person that asks Armature, and another
team's agent a capability reads. New state diagram *A2A task*.

## 4. Decisions

None new. The panel's MCP App viewer question that INC-07 left for INC-08 is settled as "leave it": a peer agent
draws no views, so nothing in A2A needs it (spec, out of scope).

## 5. Evidence

`A2aTaskStatesTest`, and links checked by the docs workflow on the pull request.

## 6. Not done and why

- **Tasks live in memory,** as the SDK keeps them; a restart forgets them, and a peer must ask again.
- **A five second wait.** The SDK's request handler waits five seconds for a task; a slower one (a request in words to
  a real model) comes back working, and the peer reads it with `tasks/get`. Not covered by a test, since no model runs
  in the build.
- **No streaming and no push notifications,** either way; the card says so.
- **Peers only from Armature's own issuer.** A peer's client must be registered with Armature's authorization server;
  tokens from another issuer are not accepted, since the production identity provider is still an open question.
- **Coarse scopes.** A peer is granted `agent:compose`, `board:read`, `board:edit`, and `answer:pin`, not scopes per
  board or per customer.
- **No credentials toward peers Armature calls.** A peer service agent must answer with no token, as MCP servers must.
- **Tool choice by a real model is not measured** for requests in words; Steve asked on Dec 21 for no tasks that need
  Ollama for now, so it is tested with a scripted model.
- **The assistant panel's MCP App viewer** still uses its own `mountMcpApp` (left, as above).
- **Carried from INC-06:** the Register button still shows to people who may not register.

## 7. INC-08 summary

Armature is now an agent among agents. Another agent, acting for a person, asks Armature for a board, an answer, or a
summary over A2A, and gets back a usable board or gadget as artifacts; it holds a token exchanged for the person, so
the person's roles and the agent's own grant both pass the AccessPolicy. An agent that only speaks words is answered
by the same assistant a person uses. And Armature asks other agents in turn: a capability names another team's agent
by its card, and that agent's skill becomes a data view.

| Part | PR | What it added |
| --- | --- | --- |
| 08a | #52 | The `a2a` module over the A2A Java SDK (replacing spring-ai-a2a): the agent card, `POST /a2a` JSON-RPC (`message/send`, `tasks/get`, `tasks/cancel`), the skills `compose-board`, `answer-with-gadget`, `summarize-board` as a Strategy registry, artifacts as data parts with links, tasks visible only to their owner |
| 08b | #53 | Peers act for a person: OAuth token exchange with an `act` claim, `PeerAgent` on the actor, the AccessPolicy capping the person's roles by the peer's scopes, `delegation-required`, the demo peer client, ADR-0031, sequence *A2A board request*, `a2a.http` |
| 08c | #54 | Requests in words through `AgentService.run`, with the assistant's tools held to the peer's grant; `A2aArtifacts` shared by skills and words |
| 08d | #55 | Armature as a client: `contributes.agents`, the `a2aclient` module, `A2aSkillSource`, activation reading the card, the demo agent *Field crews*; engine 1.2.0 |
| 08e | this | The A2A task state diagram, the context view with peer agents, the A2A path in the capability skill and guides |

**The plan's measure:** "A test peer agent requests a billing board for a customer and receives a usable artifact;
unauthorized callers are refused." It holds: `A2aPeerAgentTest` runs on a real port with the SDK's own JSON-RPC client
as the peer. The peer gets a client credentials token, exchanges Bob's token (from the device flow) for one that names
both, asks `compose-board` for a billing board for Acme Corp, and receives the board and its composition with an apply
link. A caller with no token, or a peer with only its own token, is refused with 401; a person's own token with no
agent in it gets `delegation-required`; the issuer grants a peer no scope it was not registered for; and a peer
without `board:edit` may propose but its apply is a failed task with `not-permitted`. `A2aRequestInWordsTest` shows the same in words with a
scripted model, and `A2aSkillSourceTest` shows Armature reading the Field crews agent. Not yet tried against an agent
outside this repository; the first outside peer is the next proof.

## 8. Next

INC-09, events and channels, starts from this merge. It was not started here.
