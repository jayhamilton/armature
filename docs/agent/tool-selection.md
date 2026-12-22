# Tool selection accuracy

The plan's INC-03 claims that fewer, more general tools help the assistant pick the right one, and its
guardrail 8 says such a claim needs a fixed prompt set and recorded numbers. This page says how the
numbers are made and holds them.

## The prompt set

[`prompts.json`](../../backend/src/test/resources/agent/tool-selection/prompts.json) holds 30 requests
a person might type in the assistant panel, against one fixed board ("Sales": Revenue, Monthly trend,
Top accounts, Notes):

- 6 about which boards exist or what is on this one;
- 11 single changes (add, move, or remove a gadget, add a row, change a row's layout);
- 6 that need more than one change at once (build a whole board, replace a gadget, rename and clear);
- 3 questions about errors and how Armature works;
- 4 that need no tool at all (greetings, thanks, a joke).

For each request and each tool set, the file lists every set of tools a correct answer may call: `[]`
means no tool, and `null` means the tool set has no correct answer. The intent tools allow one change
per message, so the six multi change requests have none.

## How a run is scored

`ToolSelectionEvaluation` sends every request three times through the real `/api/agent/chat` path and
records every tool the model asks to call, including calls the one change per message cap turns away.
A run is right when the set of tools called is one of the listed sets (SPEC-INC-03, decision 10), so an
extra, unasked for tool call counts as a miss. It reports:

- **Accuracy:** right runs over all runs.
- **On achievable prompts:** the same, leaving out requests the tool set cannot do at all.
- **Repeated calls:** calls to a tool already called in the same run.

## Running it

It needs a model that answers, so it is left out of every default and CI build. With Ollama running
locally (the default model, `qwen3.5:4b`, costs nothing and needs no key):

```bash
cd backend && ./mvnw test -Dgroups=tool-eval -DexcludedGroups= -Dtest=ToolSelectionEvaluation
```

To use a hosted model instead, set `AGENT_CHAT_MODEL=anthropic` and `ANTHROPIC_API_KEY` first (this is
billed by the provider). `-DtoolEval.runs=5` changes the runs per prompt. The results are written to
`backend/target/tool-selection/` as `<tool set>.json` (every run) and `<tool set>.md` (the summary
and the misses). Copy the summary into the table below with the commit it was measured at.

## Results

| Measured at | Tool set | Tools | Model | Accuracy | On achievable prompts | Repeated calls |
| --- | --- | --- | --- | --- | --- | --- |
| not yet run | intent | 7 | | | | |
| not yet run | inc03 | 3 | | | | |

The "intent" row is measured on any commit from INC-03a until INC-03b replaces the tools; the "inc03"
row from INC-03b on.

INC-05a added a fourth tool, `answer_with_gadget`, which answers a question about the person's services
from a named data view (SPEC-INC-05, decision 4). The prompt set has no questions about service data yet,
and the measurement was not run for INC-05: the owner asked on 2026-12-21 not to have work that needs a
local model run for now. When it is run, add data questions to the prompt set and an `inc05` row.
