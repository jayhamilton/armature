# Tool selection accuracy

The plan's INC-03 claims that fewer, more general tools help the assistant pick the right one, and its
guardrail 8 says such a claim needs a fixed prompt set and recorded numbers. This page says how the
numbers are made and holds them.

## The prompt set

[`prompts.json`](../../backend/src/test/resources/agent/tool-selection/prompts.json) holds 44 requests a person might
type in the assistant panel, against one fixed board ("Sales": Revenue, Monthly trend, Top accounts, Notes), while the
demo's fiber is cut:

| Group | Requests | What they ask |
| --- | --- | --- |
| boards | 6 | Which boards exist, or what is on this one |
| one change | 11 | Add, move, or remove a gadget, add a row, change a row's layout |
| several changes | 6 | Build a whole board, replace a gadget, rename, clear |
| help | 3 | Errors, and how Armature works |
| none | 4 | Greetings, thanks, a joke: no tool at all |
| service data | 8 | One fact from one service (since INC-13b) |
| outage | 6 | What is wrong with the connection and when it can be repaired, which takes two readings (since INC-13b) |

The service data and outage requests were written before the assistant had any skill, so that a skill could be measured
against them.

## How a run is scored

`ToolSelectionEvaluation` sends every request three times through the same service the chat uses and records every tool
the model asks to call, with the data view it names. `ToolSelectionScore` then says:

- **Right tools.** For the first five groups, the set of tools called is one of the sets the request lists (`[]` means no
  tool; SPEC-INC-03, decision 10). For the last two, every step was taken: the right data view or an accepted
  alternative was read. In both, a call nobody asked for is a miss, even when the answer is right.
- **Right tools and complete reply.** The reply also has the facts the request lists, such as the free crew's time. Only
  the service data and outage requests list any. A complete reply can still say something else that is wrong.
- **Repeated calls:** the same call made again in one turn.

`ToolSelectionScoreTest` runs in every build and checks the scoring, that every request names tools and data views that
exist, and that the board can be made. The evaluation itself needs a model, so no build runs it, and until INC-13b it had
never been run: it stopped before its first request.

## Running it

With Ollama running locally (the default model, `qwen3.5:4b`, costs nothing and needs no key):

```bash
cd backend && ./mvnw test -Dgroups=tool-eval -DexcludedGroups= -Dtest=ToolSelectionEvaluation
```

`-DtoolEval.label=<name>` names the result files, `-DtoolEval.runs=5` changes the runs per request, and
`-DtoolEval.groups=outage,help` asks only those groups, for a quick look. To use a hosted model instead, set
`AGENT_CHAT_MODEL=anthropic` and `ANTHROPIC_API_KEY` first (this is billed by the provider). The results are written to
`backend/target/tool-selection/` as `<label>.json` (every call and reply) and `<label>.md` (the summary and the misses).

## Results

Both columns count runs, three per request, with `qwen3.5:4b` on Ollama.

### Before skills (INC-13b, 2026-12-27)

Four built in tools and the outage map's two.

| Requests | Right tools | Right tools and complete reply |
| --- | --- | --- |
| boards | 18/18 (100%) | 18/18 (100%) |
| one change | 26/33 (79%) | 26/33 (79%) |
| several changes | 13/18 (72%) | 13/18 (72%) |
| help | 9/9 (100%) | 9/9 (100%) |
| none | 12/12 (100%) | 12/12 (100%) |
| service data | 23/24 (96%) | 23/24 (96%) |
| outage | 10/18 (56%) | 10/18 (56%) |
| **all** | **111/132 (84%)** | **111/132 (84%)** |

There were 46 repeated calls. In most outage misses the assistant read the outage and never looked for a repair crew, and
some of those replies said a repair was under way or scheduled, which nothing had told it. Most other misses are extra
calls around `compose_board`.

The seven tools from before INC-03b, and the three from INC-03b, were never measured. The INC-03 claim that fewer tools
help is still not shown.
