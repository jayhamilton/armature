# INC-08d: Armature calls other agents

Spec: [`.work/specs/SPEC-INC-08.md`](../../.work/specs/SPEC-INC-08.md), the INC-08d section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/08d-a2a-client`, from 08c (PR #54).

## 1. Goal and vision link

08a to 08c made Armature an agent others can ask. This part makes it an agent that asks others: a capability can
name another team's A2A agent by its card, and that agent's skill becomes a data view a gadget reads and the assistant
can choose, the same as a REST endpoint or an MCP tool. Serves **a manifest, not a portal**: adding an agent's data
is a manifest of a few lines.

## 2. What was built

| Piece | Contents |
| --- | --- |
| `contributes.agents` | A new contribution point: `{ "id", "name"?, "card", "description"? }`, in the schema, the validator (ids unique, the card an allowed address or a path on Armature) and the manifest model; an `A2aSkillSource` must name an agent of its manifest. The engine version is now 1.2.0 |
| `a2aclient` module | `A2aPeers` reads a card and sends `message/send` with the input as a data part and the skill in the metadata, then returns the completed task's first data artifact (or its text read as JSON). Its own HTTP client: redirects off, 3 second connect and 15 second request timeouts, every address through the allow list, and the card's JSON-RPC address only on the card's origin or itself allowed. Any failure is `data-source-unavailable` naming the agent |
| `A2aSkillSource` | The fourth data source strategy (`{ "@type": "A2aSkillSource", "agent", "skill", "input", "select", ... }`), in the capability module beside `McpToolSource` |
| `ActivationCheck.agents` | Activation reads each agent's card; a card that does not answer leaves the capability `FAILED` |
| *Field crews* | The demo's third party agent, written with the A2A SDK alone, at `/demo/a2a/field-crews`: skill `crew-availability`, with the north crew busy during the demo's outage; `capabilities/field-crews/manifest.json` registers it at startup |

## 3. Diagrams changed

Module diagrams (new `module-a2aclient`, `components`, `module-capability`) and the capabilities C4 component view,
which now shows `A2aSkillSource`, `A2aPeers`, and an outside A2A agent.

## 4. Decisions

Spec decisions carried out, with four amendments recorded in the spec's 08d item 4: activation reads the card rather
than registration (so a capability whose agent is down still registers and can be retried); no new problem type;
the client is its own module using the SDK's spec types over Armature's HTTP client, so the SDK's client transport is
now a test dependency only; and the engine version moves to 1.2.0 for the new contribution point.

Worth revisiting first: **Armature calls peers without credentials.** A peer that needs a token cannot be used yet,
as for MCP servers since INC-07.

## 5. Evidence

`A2aSkillSourceTest` on a real port, so Armature reaches the agent over HTTP as it would another organization's: the
card is read through the allow list; a gadget placed from the *Repair crews* data view reads the three crews, and
the north crew turns busy when the demo moves to its outage; the capability lists one agent; a capability whose card
does not answer fails to activate with `data-source-unavailable` naming the agent; and a source naming an agent its
manifest does not declare is refused at registration. The whole backend suite passes locally apart from the known
canvas step.

## 6. Not done and why

- **No credentials toward peers,** as above.
- **No streaming and no push** from peers: Armature waits for the finished task (15 seconds at most), and a peer that
  answers with a working task gives no data yet.
- **The assistant reaches a peer only through data views,** not as a tool of its own; enough for the demo.

## 7. Next part's entry criteria

08e (docs and the INC-08 report) starts from this merge with every check green.
