# INC-03b: The assistant on real boards

Spec: [`.work/specs/SPEC-INC-03.md`](../../.work/specs/SPEC-INC-03.md), the INC-03b section, with
decisions 13 to 17 taken under [ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch:
`inc/03b-agent-on-real-state`, from `main` at `a0b234e` (03a merged, PRs #27 and #28).

## 1. Goal and vision link

Make the assistant a first class user of the same resources as a person: it reads boards through their
links and changes them only by proposing a whole board, as the person it works for. Serves **agents are
first class users** and **no assumptions**: the assistant learns what it may do from links, so a rule
removed on the server is an option removed for it, with no tool to change.

## 2. What was built

| Piece | Contents |
| --- | --- |
| Tools | `navigate_boards`, `compose_board`, `search_help` (`AgentTools`, ADR-0029), replacing the seven intent tools and the one change per message cap (now one proposal per message) |
| As the person | The chat resolves whoever is signed in; `ActingAs` runs each tool as them, so `@PreAuthorize` and `AccessPolicy` decide; refusals come back to the model as text with their help page |
| Gadget library | The hosts' `library.json` on the backend's classpath (`GadgetLibrary`), with `semanticTypes` on every entry in both hosts; composed gadgets start from the library's defaults and are stored as the hosts store gadgets |
| Help search | `HelpCatalog.pages()` and `HelpSearch`, word based; relation pages are now part of the served catalog |
| Jackson 3 | The agent module and its tests moved to `tools.jackson`; `jackson-databind` is no longer declared |
| Harness | `ToolSelectionEvaluation` signs in as Alice and makes the fixture's board, so the INC-03 tools are measured on real state |

Removed: `AgentToolRegistry`, the `add_gadget` property pass (`GadgetPropertySchema`) and their tests.

## 3. Diagrams changed

The module diagrams: the agent module now depends on board, identity, help, and problem
(`module-agent`, `components`, and the modules whose views show it).

## 4. Decisions

Decisions 13 to 17 in the spec, and ADR-0029: tools act as the person through `ActingAs`; the chat stays
open to everyone; composed gadgets are stored as the hosts store gadgets; a kept gadget named without a
type or properties keeps its own (amends 03a); help is searched by words.

## 5. Evidence

- Backend: the full suite passes locally on Linux with Docker (PostgreSQL included), 7 tests of them new:
  - `AgentToolsTest` (5): navigation from the board list to a board and its links; a new board composed
    with gadgets the hosts can show, unknown property keys dropped, a second proposal refused; a board
    reshaped without wiping a kept gadget; refusals as text (not signed in, unknown gadget type, missing
    board, another organization's board); help found for "locked" and "412".
  - `GadgetLibraryTest` (2): both hosts carry the same library; every entry says what it shows.
- `AgentServiceTest` (live model, opt in) rewritten for the new tools; not run here (no model).
- `check-svg.sh` up to date; `ModularityTest` passes with the agent module's new dependencies.
- GitHub checks: on the pull request.

## 6. Not done and why

- **The panel showing a proposal, Apply, Reject, Undo:** 03d. Until then the in app assistant answers
  and searches help, but the hosts call the chat without their session, so it says a sign in is needed
  to read or change boards.
- **MCP authorization and help as MCP resources:** 03c. Over MCP the tools are listed but find nobody
  signed in.
- **Structured output for composed gadgets' values:** the `add_gadget` pass went with that tool. Composed
  gadgets start from library defaults plus the values the model gives; bringing the schema constraint
  back for them is a candidate once the tool selection numbers are in.
- **The tool selection numbers:** waiting on the owner's choice of model.
- **A test with a scripted model** driving a whole chat turn: the tools are tested directly; the live
  model test covers the wiring when a model is available.

## 7. Next increment's entry criteria

03c starts from this merge: `AgentTools` takes the person from the tool context, which the MCP server
fills from the bearer token.

Size: about 2,400 changed lines, but 1,230 of them are deletions of the intent tools; about 1,140 lines
added (production 620, tests 330, docs, spec, and this report 190), under the 1,500 guideline for new code.
