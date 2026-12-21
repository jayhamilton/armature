# INC-03d: assistant panel shows a proposed board

Spec: [`.work/specs/SPEC-INC-03.md`](../../.work/specs/SPEC-INC-03.md), the INC-03d section, with
decisions 21 and 22 taken under [ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch:
`inc/03d-assistant-panel`, from `main` at `9da2c9d` (03c merged, PR #30).

## 1. Goal and vision link

Put the assistant's whole board proposals in front of the person in the React app: what would change, in
plain words, and one button for each thing they may do with it. Serves **one request builds a full board,
shown as a diff, applied atomically, undoable**, and **every error tells you what to do next**: any problem
can now be handed to the assistant.

## 2. What was built

| Piece | Contents |
| --- | --- |
| Assistant run machine | `assistant-run-machine.ts` in core: `idle`, `waiting`, `thinking`, `replying`, `failed`, driven by the turn's AG-UI events; `startAssistantRun()` for hosts without XState |
| Compositions in core | `board-composition.ts`: the resource's shape, `compositionActions` (from its links only), `describeChange` (a diff line in plain words), `CompositionClient` (load, take a transition, refusals as `ProblemError`); the `board-composition` ui part resolves to the composition's link |
| Session for the panel | `HostSync` gains `signedIn`, `backendUrl`, `headers`, `compositions()`, `refresh()`; the React panel sends its chat through the dev server's proxy with the CSRF header, so the assistant acts as the person signed in |
| React card | `BoardCompositionCard`: title and state, the diff, Apply, Reject, and Undo where the links offer them; pulls the boards after Apply or Undo; a refusal shows the problem's title and detail |
| Ask the assistant | A button on every `ErrorPresenter` dialog; core's `explainProblemPrompt` turns the problem into the question; the panel opens and sends it |
| Proxy | `/boardComposition` and `/api/agent/` join the React dev and preview proxy |
| Conformance | The chat stub matches any origin, so it serves the React host's same origin chat and the Angular host's direct one |

## 3. Diagrams changed

- New state diagram: [assistant run](../architecture/state/assistant-run.svg), written by its test.
- The state diagrams index now lists board composition and assistant run.

## 4. Decisions

- **21:** the composition conformance scenario lands in 03e with the Angular card, since the suite runs
  every host with no host specific branches.
- **22:** *Ask the assistant* sends words (what the person saw, plus the problem's type and code), not
  the problem object, so the conversation reads naturally and the request needs no new field.

## 5. Evidence

- Core: 124 tests pass, new ones for the run machine (states, busy and thinking, failure and recovery,
  its diagram), compositions (actions from links only, plain words for each change, following the
  composition's own link with the CSRF header, a 409 as a problem), the resolver registry, and the
  explain prompt.
- React: `tsc -b` and `vite build` pass; `oxlint` finds nothing in the changed files.
- Conformance suite type checks; it runs in CI on the pull request.
- GitHub checks: on the pull request.

## 6. Not done and why

- **Angular:** 03e, next, on the same machine, client, and prompt from core.
- **The conformance scenario** for a composition: 03e (decision 21).
- **Selecting the new board on Apply:** the board list redraws and the person picks it; choosing for
  them can wait for feedback.
- **Tool selection numbers:** the evaluation needs a model, and Steve is choosing how it runs.

## 7. Next increment's entry criteria

03e starts from this merge: the Angular panel uses `startAssistantRun`, `CompositionClient`,
`describeChange`, and `explainProblemPrompt` from core, sends its chat through its proxy, and the
composition scenario runs in both hosts.

Size: about 820 changed lines, under the 1,500 guideline.
