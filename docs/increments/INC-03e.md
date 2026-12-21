# INC-03e: the Angular assistant, and INC-03 as a whole

Spec: [`.work/specs/SPEC-INC-03.md`](../../.work/specs/SPEC-INC-03.md), the INC-03e section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/03e-angular-assistant`,
from 03d (PR #31).

## 1. Goal and vision link

Bring the Angular host to where 03d left React, prove both with one conformance suite, and close INC-03.
Serves **one request builds a full board, shown as a diff, applied atomically, undoable** in every host,
and **every error tells you what to do next**.

## 2. What was built

| Piece | Contents |
| --- | --- |
| Angular panel | Core's assistant run machine decides *busy* and *thinking*; the chat goes through `ng serve`'s proxy with the session and its CSRF header (`/api/agent` joins `proxy.conf.json`) |
| Angular card | `BoardCompositionCardComponent`: the same labels and buttons as React's card, from the same core client and plain words |
| Ask the assistant | On the Angular `ErrorPresenter`, sending core's `explainProblemPrompt` to the panel |
| Conformance | *A proposed board shows its changes, and applies and undoes only through its links* (both hosts, composition served by `stubComposition`); *Ask the assistant hands the problem to the assistant panel* (both hosts, on a real sync conflict) |
| Flaky scenario | *Move and remove* read the gadget's position before the assistant panel pushed the board aside, so the position it compared against was stale; it now opens the panel first and waits for the gadget to stop moving (`settledGadgetX`) |
| Sequences | [Compose a board](../architecture/sequences/compose-a-board.svg) and [explain an error](../architecture/sequences/explain-an-error.svg) |

## 3. Diagrams changed

Two new sequences, listed in the sequences index.

## 4. Decisions

None new; 21 and 22 (from 03d) are carried out here.

## 5. Evidence

- Angular: `ng build` passes.
- Conformance suite type checks; it runs both hosts in CI on the pull request.
- GitHub checks: on the pull request.

## 6. Not done and why

- **Tool selection numbers:** the evaluation (`ToolSelectionEvaluation`, 30 fixed prompts) needs a
  model, and running one costs money or needs Steve's machine; it waits on his choice. The harness, the
  "before" commit (`b374c6b`) and the "after" code are ready, and `docs/agent/tool-selection.md` takes
  the numbers.
- **Selecting a new board when its composition is applied:** the list redraws and the person picks it.
- **GitHub Pages** for the user guide still waits on the repository's Pages setting.

## 7. INC-03 summary

The assistant now works on real boards, as the person signed in, through the same resources and
permissions as the web apps, in both hosts and for outside MCP clients.

| Part | PR | What it added |
| --- | --- | --- |
| 03a1 | #27 | `/boardComposition`: a whole board proposed as a diff, applied in one transaction, rejected, or undone as a new change; `composition-out-of-date` when the board moved on |
| 03a2 | #28 | The tool selection harness and its fixed prompt set |
| 03b | #29 | Three tools instead of seven: `navigate_boards` (follows links), `compose_board` (proposes whole boards), `search_help`; every call acts as the person and is checked by the access policy |
| 03c | #30 | The MCP server needs a token from Armature's issuer, says how to get one (RFC 9728), and runs its tools as the token's person; help pages as MCP resources |
| 03d | #31 | Core's assistant run machine, composition client and explain prompt; the React panel's card and *Ask the assistant* |
| 03e | this | The Angular host on the same pieces; both hosts in one conformance suite; sequences |

Changed lines across INC-03, from the pull requests: about 5,500 added and 1,300 removed (03b removed
the old seven tools and their schema code).

The plan's measure for INC-03 is tool selection accuracy before and after the tools changed. It is not
taken yet: see section 6.

## 8. Next increment's entry criteria

INC-04 (data source strategies) starts from this merge with every check green.

Size: about 590 changed lines, under the 1,500 guideline.
