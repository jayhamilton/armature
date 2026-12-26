# SPEC-INC-08: A2A agent

Status: **decided on 2026-12-26 under [ADR-0025](../../docs/adr/0025-increments-proceed-without-approval.md).**
The decisions below were taken as recommended. Started from `a62b5ab` (INC-07 complete, PR #51).

The plan's INC-08: "Activate the A2A autoconfiguration; agent card with goal level skills (`compose-board`,
`answer-with-gadget`, `summarize-board`); executor over `AgentRuntime`; results as artifacts (text, gadget or board
JSON as a data part, link to the board); agent card security schemes, client credentials, and the acting user
carried as a delegated claim so the peer and the user it acts for both pass through the AccessPolicy; optional A2A
client source for peer service agents."

Expected outcome (plan): "A test peer agent requests a billing board for a customer and receives a usable
artifact; unauthorized callers are refused." Documentation: context C4 updated with peer agents; sequence *A2A
board request*; A2A task state SVG.

## Goal and vision outcome

**Deliver anywhere** (roadmap row 08). Until now a board, an answer, or a summary reached a person only through
Armature's own hosts or an MCP client. After INC-08 another organization's agent (a billing system's agent, a CRM's
agent) asks Armature for one by its goal, the way it would ask any A2A agent, and gets back something it can use
without knowing Armature's REST API: the board or gadget as JSON, a short text, and links back to the live thing.
It does so for a named person, and can never do more than that person could, nor more than the person and
Armature's issuer allowed that agent.

## Split (decision 1)

| Part | Scope | Demo |
| --- | --- | --- |
| **08a** | The A2A server: the A2A Java SDK instead of spring-ai-a2a (decision 2); module `a2a`; the agent card at `/.well-known/agent-card.json` with the three skills; JSON-RPC at `POST /a2a` (`message/send`, `tasks/get`, `tasks/cancel`); `ArmatureAgentExecutor` over a registry of `SkillHandler`s; structured requests as a data part (decision 3); artifacts; tasks visible only to whoever started them | API test: a signed in caller sends `compose-board` with a billing board's rows and gets a completed task whose artifacts hold the proposed board as JSON and the links to apply it; `summarize-board` and `answer-with-gadget` answer the same way; another person's task is not found |
| 08b | Peers act for a person: a registered peer client gets a token with client credentials, exchanges the person's token for one that names both (RFC 8693, `act` claim); `PeerAgent` on `Actor`; the AccessPolicy caps the person's permissions by the peer's granted scopes; `/a2a` refuses a caller that is not an agent acting for a person (`delegation-required`); security schemes on the card; the demo peer client; ADR-0031; sequence *A2A board request* | End to end on a real port: a test peer agent, using only the SDK's JSON-RPC client and the issuer's token endpoint, asks for a billing board for Bob's customer and applies it; with no token, a token of its own alone, or a token without the scope, it is refused |
| 08c | Requests in words: a text part runs the assistant (`AgentService.run`, the plan's `AgentRuntime`) as the delegated person; its proposal or answer becomes the same artifacts; the reply text is a text artifact | API test with a scripted chat model: "a billing board for my customer" calls `compose_board` and the task carries the proposed board |
| 08d | Armature as an A2A client: a manifest's `contributes.agents` names a peer agent by its card; `A2aSkillSource` (a data source strategy) reads a skill's data artifact; the demo peer *Field crews*, written with the A2A SDK alone | API test: registering the field crews manifest reads the card; a data view over its `crew-availability` skill reads the crews |
| 08e | Docs and report: context C4 with peer agents, A2A task state SVG, `AGENTIC_PROTOCOLS.md`, `MODEL_INTEGRATION.md`, dependency policy and audit, manifest reference, help pages, INC-08 summary | (docs only) |

Each part is one branch and pull request (`inc/08a-a2a-server` and so on), merged on green checks.

## The agent card

Served unauthenticated at `/.well-known/agent-card.json` (A2A 0.3, the path the SDK and spring-ai-a2a use):

| Member | Value |
| --- | --- |
| `name`, `description` | `Armature`, what it does for a peer |
| `url` | `${armature.identity.issuer}/a2a`, `preferredTransport` `JSONRPC`, `protocolVersion` `0.3.0` |
| `version` | the backend's version |
| `capabilities` | no streaming, no push notifications (decision 6) |
| `defaultInputModes` | `application/json`, `text/plain`; `defaultOutputModes` the same |
| `skills` | `compose-board`, `answer-with-gadget`, `summarize-board`, each with its input as an example data part and the scopes it needs (08b) |
| `securitySchemes`, `security` | (08b) `armature` (OAuth 2, client credentials flow at the issuer's token endpoint, with the token exchange described) |

## Requests and artifacts (decision 3)

A message names its skill in `metadata.skill`, or carries a data part with `skill`; its input is the data part:

| Skill | Data part | Artifacts |
| --- | --- | --- |
| `compose-board` | `{ "skill": "compose-board", "boardId"?, "title", "description"?, "rows": [{ "layout", "gadgets": [{ "type", "title", "column"?, "values"? }] }], "apply"?: false }` | `board` (data: the board as it would look, or as it is once applied, with its gadgets); `composition` (data: the proposal's id, state, changes, and links `apply`, `reject`, `board`); a text artifact saying what was proposed or done |
| `answer-with-gadget` | `{ "skill": "answer-with-gadget", "question", "view", "title"?, "type"? }` | `gadget` (data: componentType, title, properties with the data source, and the value read now); a text artifact; links `answer` and `pin` |
| `summarize-board` | `{ "skill": "summarize-board", "boardId" }` | `summary` (text: the title, state, and each row's gadgets with what they show); `board` (data) |

Links are absolute, from `armature.identity.issuer`. A request that does not fit fails the task with a message
saying what was wrong (task state `failed`, the problem's slug and help link in the status message's metadata);
a refusal by the services (not found, not permitted) fails it the same way, so a peer sees why. JSON-RPC errors
are kept for protocol faults (bad JSON, unknown method, a task that is not the caller's).

## Scope of INC-08a

1. **Dependency** (decision 2): `io.github.a2asdk:a2a-java-sdk-server-common` and
   `a2a-java-sdk-client-transport-jsonrpc` (0.3.3.Final, the versions spring-ai-a2a 0.3.0 already brought), in
   place of `spring-ai-a2a-server-autoconfigure`; the autoconfiguration exclusions go.
2. **Module `a2a`** (allowed dependencies `agent`, `answer`, `board`, `datasource`, `identity`, `patterns`,
   `problem`): `A2aConfiguration` (the SDK's `DefaultRequestHandler`, `InMemoryTaskStore`, `InMemoryQueueManager`,
   push notifications off, a bounded executor), `ArmatureAgentCard`, `A2aController`, `ArmatureAgentExecutor`,
   `SkillHandler` (Strategy, registered by skill id), `ComposeBoardSkill`, `AnswerWithGadgetSkill`,
   `SummarizeBoardSkill`, `A2aTaskOwners`.
3. **`POST /a2a`:** JSON-RPC 2.0, read and written with the SDK's own mapper (its spec types carry Jackson 2
   deserializers). `message/send`, `tasks/get`, `tasks/cancel`; any other method is `-32601`. Needs a signed in
   caller (08a: any; 08b: an agent acting for a person). The caller goes to the executor in the call context.
4. **Tasks are the caller's:** `A2aTaskOwners` records who started each task; `tasks/get`, `tasks/cancel`, and a
   message continuing a task answer `-32001 TaskNotFoundError` to anyone else (ADR-0024: unreadable is not found).
5. **Docs:** module diagram; the dependency policy and audit rows (decision 2); problem pages unchanged (refusals reuse existing problems). The `.http` walkthrough waits for 08b, which adds the token steps a peer needs.

## Scope of INC-08b

1. **Issuer:** the demo peer client `armature-peer-demo` (`client_secret_basic`; grants `client_credentials` and
   token exchange; scopes `agent:compose board:read board:edit answer:pin`). A token exchanged with an actor token
   carries `act: { "sub": <peer client id> }` (the issuer's token customizer) and the scopes the peer asked for.
2. **Identity:** `PeerAgent(clientId, granted)` (`@ValueObject`); `Actor.peer` (null for a person on their own);
   `Principals` reads `act` and `scope` from a token; `ActingAs` keeps the peer, so method security sees the same
   actor. `AccessPolicy` gains `PeerGrantRule` (Specification): when a peer acts, it must hold the permission
   too. As built: `AuthorizationMatrixTest` and `docs/security/permissions.md` stay a matrix of people (a peer only
   ever removes permissions, so it adds no row that grants anything); `AccessPolicyTest` covers the peer rule, and
   `docs/security/README.md` gains *Agents acting for a person*. `AccessPolicy.peerGrants` answers for a step that
   names no resource yet (proposing a new board).
3. **`/a2a`** refuses a caller without a peer (`delegation-required`, 403, help page); each skill states the
   permissions the peer must hold (`compose-board`: `agent:compose`, and `board:edit` to apply;
   `answer-with-gadget`: `answer:pin`; `summarize-board`: `board:read`).
4. **Card:** `securitySchemes.armature` (OAuth 2, `clientCredentials` with the token URL and the four scopes, the
   exchange in its description) and per skill `security`.
5. **Test peer agent** (`A2aPeerAgentTest`, real port): client credentials, token exchange of Bob's token (from the
   device flow), `message/send` through the SDK's `JSONRPCTransport`; refusals.
6. **ADR-0031** *A2A peers act for a person*; sequence *A2A board request*; `docs/security/README.md`;
   `backend/http/a2a.http` with the token steps.

## Scope of INC-08c

1. **`AgentService.run(message, actor)`** (agent module): one assistant turn without streaming; returns the reply
   text and the parts its tools recorded (composition, answer). The chat endpoint keeps streaming.
2. **Executor:** a message without a structured skill request is a request in words: the text goes to `run` as the
   delegated actor; the turn's composition becomes the `board` and `composition` artifacts, its answer the
   `gadget` artifact, and its reply the text artifact. A skill named in `metadata.skill` is added to the prompt.
3. **Test:** a scripted `ChatModel` (test configuration) that calls `compose_board` and then replies.
4. As built: `A2aArtifacts` holds the artifacts a proposal or answer becomes, for skills and words alike; and
   `AgentActions` checks the peer's grant for proposing, applying, and answering, so the assistant's tools are held to
   it when a peer asks in words.

## Scope of INC-08d

1. **Manifest:** `contributes.agents: [{ "id", "card" }]` (card URL absolute on an allowed host, or `/` for this
   backend); registering reads the card (name, skills); activation checks it answers.
2. **`A2aSkillSource`** (capability module, a `DataSourceStrategy`): `{ "@type": "A2aSkillSource", "agent",
   "skill", "input" }` sends `message/send` with the input as a data part and returns the first data artifact.
   Calls are made without credentials (a peer that needs them is a later increment, as for MCP servers).
3. **Demo peer** *Field crews* at `/demo/a2a/field-crews` (card and JSON-RPC), using the A2A SDK alone; skill
   `crew-availability`; `capabilities/field-crews/manifest.json`; registered at startup like Outage map.
4. As built: activation reads the card, not registration, so a capability whose agent is down still registers and
   can be retried, as for MCP servers; there is no new problem type, a card or call that fails is
   `data-source-unavailable` naming the agent; the client is its own module, `a2aclient`, using the SDK's spec types
   with Armature's own HTTP client (redirects off, timeouts, the address allow list), so the SDK's client transport
   stays a test dependency; and the engine version becomes 1.2.0, since `agents` is a new contribution point.

## Out of scope

- Streaming (`message/stream`, `tasks/resubscribe`) and push notifications.
- The authenticated extended card.
- A peer that is not registered with Armature's issuer (an external issuer's tokens; the production identity
  provider is still an open question in the plan).
- Credentials toward peer agents that Armature calls (08d calls without them).
- Moving the assistant panel's MCP App viewer onto the gadget path (INC-07 left it for INC-08): a peer draws no
  views, so nothing in INC-08 needs it; it stays a limit.
- Durable tasks: tasks live in memory, as the SDK keeps them.

## Decisions taken

1. **Five parts:** server, delegation, words, client, docs, so each merge leaves everything working, and the
   security part is reviewed on its own.
2. **The A2A Java SDK directly, not spring-ai-a2a** (the comparison the plan schedules). spring-ai-a2a 0.3.0 is
   three controllers and a chat executor over the SDK: its message endpoint is `POST /` (the backend's root), it
   passes no caller to the SDK (its own comment says auth context is not supported yet), its task endpoints serve
   any task to anyone, and its executor sends text to a `ChatClient`. Everything Armature needs (request handler,
   task store, queue, task updater, spec types, JSON-RPC client) is in the SDK it wraps, an official protocol SDK
   like the MCP SDK the policy keeps. So the plan's "activate the A2A autoconfiguration" becomes "configure the
   SDK in the `a2a` module", and the policy row changes from Watch to Not adopted, with the SDK added as Keep.
3. **Structured requests first, words second.** A peer is a program: a data part with the skill's input is
   deterministic, testable without a model, and cannot be talked into another skill. Text still works (08c) for
   peers that only speak words, through the same assistant and tools as a person.
4. **compose-board proposes; `apply: true` applies in the same task** when the person and the peer both may.
   Proposals are how agents change boards in Armature (INC-03); a peer that has to hand back a usable board for
   its own user can apply at once, and is held to `board:edit` like a person pressing Apply.
5. **The person comes from the token, by token exchange, not from the request.** A claim in the message would let
   any peer name any person. RFC 8693 delegation is what Spring Security's issuer already implements: the peer
   proves itself with client credentials, the person's own token proves their consent, and the issued token names
   both (`sub` the person, `act.sub` the peer, `scope` what the peer may do). The AccessPolicy then answers for
   both: the person's roles, capped by the peer's scopes.
6. **No streaming or push yet.** The three skills finish in well under a second with structured input;
   `message/send` returning the finished task is enough, and the card says so honestly.
7. **Refusals by Armature's services fail the task; protocol faults are JSON-RPC errors.** A peer reading a task
   sees the problem's slug and help link, as the assistant sees them; a task that is not the caller's is not
   found, as a board is.
