# INC-08c: Requests in words

Spec: [`.work/specs/SPEC-INC-08.md`](../../.work/specs/SPEC-INC-08.md), the INC-08c section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/08c-requests-in-words`, from 08b
(PR #53).

## 1. Goal and vision link

Not every peer agent builds a skill's data part; many only speak words. This part answers them through the plan's
`AgentRuntime`: the same assistant a person talks to, with the same tools, acting as the person and capped by the
peer's grant, whose proposal or answer comes back as the same artifacts a skill hands back. Serves **deliver
anywhere**: a peer needs no knowledge of Armature's gadget types to get a board.

## 2. What was built

| Piece | Contents |
| --- | --- |
| `AgentService.run` | One assistant turn without streaming: the chat turn's system prompt, tools, contributed tools, and tool context, returning the reply and the parts its tools recorded (`AssistantTurn`). The chat endpoint keeps streaming |
| `RequestInWords` | A message with text and no data part goes to `run` as the delegated person, with a line telling the model that an agent asked (and which skill, when the message named one); a proposal becomes `board` and `composition`, an answer `gadget`, and the reply the `summary`. A model that cannot answer fails the task, saying to send the skill's input as data instead |
| `A2aArtifacts` | The artifacts a proposal or answer becomes, shared by the skills and the words path |
| `AgentActions` | Checks the peer's grant itself (`agent:compose` to propose, `board:edit` to apply, `answer:pin` to answer), so the assistant's tools are held to it too, even for a new board, which the policy cannot check before it exists |

## 3. Diagrams changed

None.

## 4. Decisions

Spec decision 3 (structured first, words second) is carried out. One amendment: the peer's grant for proposing and
answering moved into `AgentActions`, beside what those actions do, so a peer asking in words cannot reach through the
assistant what it could not ask for directly. A person acting themselves passes these checks as before.

Worth revisiting first: **the SDK's request handler waits five seconds for a task.** A real model often takes longer;
the peer then gets the task while it is still working and reads it again with `tasks/get`. That is A2A's normal
pattern, but no test covers it, since no model runs in the build.

## 5. Evidence

`A2aRequestInWordsTest`, with a scripted chat model in place of Ollama (no model needed, as the owner asked on
2026-12-21) that calls `compose_board` through Spring AI's real tool calling manager: "a billing board for my customer
Acme Corp" comes back as a proposed board with its apply link and the reply as the summary, and the system prompt says
an agent asked; a named skill reaches the prompt as the peer's goal; a peer granted only `board:read` gets no proposal,
because the tool was refused with "not granted 'agent:compose'". The 08a and 08b tests pass over `A2aArtifacts`. The
whole backend suite passes locally apart from the known canvas step.

**Not measured:** how well a real model turns a peer's words into the right board; that needs a model run, which waits
until the owner wants one.

## 6. Not done and why

- **No streaming** of the assistant's reply to a peer; the card says the agent does not stream.
- **One proposal per request,** as for a person's chat turn.

## 7. Next part's entry criteria

08d (Armature as an A2A client) starts from this merge with every check green.
