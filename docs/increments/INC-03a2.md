# INC-03a2: Tool selection harness

Spec: [`.work/specs/SPEC-INC-03.md`](../../.work/specs/SPEC-INC-03.md), INC-03a scope 9, with decisions
9, 10, and 12 taken under [ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch:
`inc/03a2-tool-selection-harness`, from `main` at `5372f49` (INC-02 complete, PR #26).

## 1. Goal and vision link

Make the plan's INC-03 claim measurable before anything changes: "tool count drops from 7 to 3 or
fewer; tool selection accuracy measured before and after on a fixed prompt set" (guardrail 8,
"measured claims only"). This part adds the prompt set and the harness while the assistant still has
its seven intent tools, so the "before" number is taken on exactly those.

## 2. What was built

| Piece | Contents |
| --- | --- |
| Prompt set | `agent/tool-selection/prompts.json`: 30 requests against one fixed board, each with every acceptable set of tools for the intent tools and for the INC-03 tools (`null` where a tool set cannot do it) |
| Harness | `ToolSelectionEvaluation`: each request three times through the real `/api/agent/chat`, every tool the model asks for recorded at Spring AI's `ToolCallingManager` (so calls the one change cap turns away count too), results in `target/tool-selection/` |
| Opt in | Tagged `tool-eval`, excluded from the default build and from the Windows CI run; it skips when no model answers |
| Docs | [`docs/agent/tool-selection.md`](../agent/tool-selection.md): the prompt set, the scoring, how to run it, and the table the numbers go in |

## 3. Diagrams changed

None.

## 4. Decisions

Decision 9: the evaluation runs against the configured model, outside CI. Decision 10: a run is right
only when the model calls exactly an acceptable set of tools, three runs per request. Decision 12: the
harness ships apart from the composition resource.

## 5. Evidence

- The full backend suite passes locally; the harness compiles and skips, as it should with no model
  here.
- A throwaway check (not committed) confirmed the recording `ToolCallingManager` is the one the
  application's chat model uses, so every tool call the model asks for is seen.
- **No accuracy number yet.** No model is reachable from the build machine, and none is in CI. The
  owner's run (Ollama on their machine at no cost, or a hosted model with their API key) fills the
  "intent" row; it waits on the owner.

## 6. Not done and why

- **The numbers themselves:** need a model run, above.
- **The "inc03" row:** after 03b replaces the tools.

## 7. Next increment's entry criteria

The "intent" row can be measured on this merge or any commit before 03b merges. 03b changes the chat
request (it signs in), and the harness with it.

Size: about 300 changed lines plus the 540 line prompt set, under the 1,500 guideline.
