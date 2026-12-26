# INC-08a: The A2A server

Spec: [`.work/specs/SPEC-INC-08.md`](../../.work/specs/SPEC-INC-08.md), the INC-08a section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/08a-a2a-server`, from `a62b5ab`
(INC-07 complete, PR #51).

## 1. Goal and vision link

The first part of INC-08 makes Armature an A2A agent another program can find and ask: an agent card that lists
three goal level skills, and a JSON-RPC endpoint that turns a request for one of them into a task whose artifacts
are usable as they stand (a board as JSON, a gadget with its value, a summary in words, and links back to each).
Serves **deliver anywhere**: a board reaches a caller that has never seen Armature's REST API.

## 2. What was built

| Piece | Contents |
| --- | --- |
| Dependency | The A2A Java SDK (`a2a-java-sdk-server-common`, `a2a-java-sdk-client-transport-jsonrpc`, 0.3.3.Final) in place of `spring-ai-a2a-server-autoconfigure` 0.3.0; the autoconfiguration exclusions are gone |
| Module `a2a` | `A2aServer` (the SDK's request handler, in memory task store and queues, a bounded pool, push off), `A2aController`, `ArmatureAgentCard`, `ArmatureAgentExecutor`, `SkillHandler` with three skills, `A2aTaskOwners`, `BoardArtifacts`, `A2aLinks` |
| `GET /.well-known/agent-card.json` | Open to everyone: name, the JSON-RPC address (from `armature.identity.issuer`), no streaming or push, and the skills taken from the registered handlers |
| `POST /a2a` | JSON-RPC 2.0, read and written with the SDK's mapper: `message/send`, `tasks/get`, `tasks/cancel`; others are `-32601`. Needs a signed in caller; a task is only the caller's (`-32001` to anyone else) |
| `compose-board` | A data part with the board's title and rows proposes it through the same code as the assistant's `compose_board`; `apply: true` applies it. Artifacts `board` (the proposal, or the board with its gadgets once applied), `composition` (state, changes, and the links the person may follow), `summary` |
| `answer-with-gadget` | A question and a data view: artifact `gadget` (type, title, properties with the data source, the value read now, links to the answer and to pin it), `summary` |
| `summarize-board` | A board id: artifact `summary` (title, state, each row's gadgets) and `board` |
| Agent module | `AgentActions`: what `compose_board` and `answer_with_gadget` do, moved out of `AgentTools` so a skill and a tool run the same code; `AgentTools` keeps its words to the model |
| Docs | The dependency policy (plan) and audit rows; the strategy registry page's fifth example; module diagram `module-a2a` and the component view; the pattern catalog |

A refusal by the services (a board not found, a permission missing, a gadget type that does not exist) fails the
task: its status message says why and carries the problem's slug and help link. JSON-RPC errors are kept for faults
in the protocol itself.

## 3. Diagrams changed

`docs/architecture/modules/components.svg` (the new module) and `module-a2a.svg`. The context view gains peer
agents in 08e, with the sequence in 08b.

## 4. Decisions

Spec decisions 2, 3, 4, 6, and 7 are carried out. Worth revisiting first: **decision 2, the SDK instead of
spring-ai-a2a.** The plan said to activate the autoconfiguration; doing so would have put the message endpoint at
the backend's root with no caller passed to the executor and tasks readable by anyone, so Armature configures the
same SDK pieces itself. The plan's dependency table now says so.

One amendment: the `.http` walkthrough moved to 08b, because a walkthrough a peer can follow needs the token steps
that 08b adds.

## 5. Evidence

`A2aAgentTest` (real port, 10 tests): the card is open and lists the three skills; `/a2a` with no token is a 401
problem; `compose-board` proposes a billing board with the link to apply it, and with `apply` hands back the board
as created, readable by Bob and not found for Carol in another organization; `summarize-board` describes it in words
and JSON; `answer-with-gadget` reads the demo billing charges and offers the pin link; a board that is not there
fails the task with `resource-not-found` and its help page; a request with no skill, an unknown skill, or no rows
fails saying what was wrong; another person's task is `-32001`; bad JSON, an unknown method, and missing params are
`-32700`, `-32601`, and `-32602`. `AgentToolsTest` and `AnswerWithDataTest` still pass over `AgentActions`. The
whole backend suite passes locally apart from the known canvas step.

## 6. Not done and why

- **Any signed in person may call `/a2a` for now:** 08b requires an agent acting for a person, with the peer's
  scopes capping what it may do.
- **Requests in words fail:** a text part with no skill is answered in 08c, through the assistant.
- **Tasks are kept in memory,** as the SDK keeps them, and are lost on restart.

## 7. Next part's entry criteria

08b (peers act for a person) starts from this merge with every check green.
