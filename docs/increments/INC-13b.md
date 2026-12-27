# INC-13b: The assistant, measured

Spec: [`.work/specs/SPEC-INC-13.md`](../../.work/specs/SPEC-INC-13.md). Branch: `inc/13b-skill-baseline`.

## 1. Goal and vision link

Guardrail 8 says measured claims only. Before the assistant is given a skill, there has to be a number to compare with.

## 2. What was built

- **`ToolSelectionEvaluation` runs.** It had never been run. It stopped before its first request, because it placed
  gadgets with nobody signed in, and it had no web server, so no service data could be read.
- **14 new requests:** 8 for one fact from one service, 6 about an outage, which take two readings.
- **`ToolSelectionScore`** also checks which data view was read, and that the reply has the facts asked for.
- **`ToolSelectionScoreTest`** runs in every build, so the evaluation cannot stop working unnoticed again.

## 3. Diagrams changed

None.

## 4. Decisions

In the spec. The owner had asked on 2026-12-21 for no work that needs a local model, and asked for this run on 2026-12-27.

## 5. Evidence

[`docs/agent/tool-selection.md`](../agent/tool-selection.md): 111 of 132 runs right (84%), and 10 of 18 (56%) for outages.

## 6. Not done and why

- **The older tool sets were not measured,** so the INC-03 claim about fewer tools is still not shown.
- **Three runs per request** show large differences only. The outage requests are 18 runs.
- **A complete reply is not a true one:** the check looks for the facts asked for, not for things made up around them.

## 7. Next part's entry criteria

Met: a recorded baseline, with requests fixed before any skill exists.
