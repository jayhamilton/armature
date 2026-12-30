# Tool selection accuracy

The plan's INC-03 claims that fewer, more general tools help the assistant pick the right one, and its
guardrail 8 says such a claim needs a fixed prompt set and recorded numbers. This page says how the
numbers are made and holds them.

## The prompt set

[`prompts.json`](../../backend/src/test/resources/agent/tool-selection/prompts.json) holds 55 requests a person might
type in the assistant panel, against one fixed board ("Sales": Revenue, Monthly trend, Top accounts, Notes), while the
demo's online store is slow:

| Group | Requests | What they ask |
| --- | --- | --- |
| boards | 6 | Which boards exist, or what is on this one |
| one change | 11 | Add, move, or remove a gadget, add a row, change a row's layout |
| several changes | 6 | Build a whole board, replace a gadget, rename, clear |
| help | 3 | Errors, and how Armature works |
| none | 4 | Greetings, thanks, a joke: no tool at all |
| service data | 8 | One fact from one service (since INC-13b) |
| slowdown | 6 | Why the site is slow and when someone can help, which takes two readings (since INC-13b) |
| write in a gadget | 6 | Put, change, or shorten the words of the board's Text gadget (since INC-15a) |
| capabilities | 5 | Which capabilities are installed, whether one is active, and what one adds (since INC-20a) |

Since INC-18c the assistant is given the guide's best sections with a help question, so a help request is right with
`search_help` or with no tool at all: the answer may already be in the sections it was given.

The service data and slowdown requests were written before the assistant had any skill, so that a skill could be measured
against them.

## How a run is scored

`ToolSelectionEvaluation` sends every request three times through the same service the chat uses and records every tool
the model asks to call, with the data view it names. `ToolSelectionScore` then says:

- **Right tools.** For the first five groups, the set of tools called is one of the sets the request lists (`[]` means no
  tool; SPEC-INC-03, decision 10). For the last three, every step was taken: the right data view or an accepted
  alternative was read. In both, a call nobody asked for is a miss, even when the answer is right.
- **Right tools and complete reply.** The reply also has the facts the request lists, such as the free engineer's time. Only
  the service data and slowdown requests list any. A complete reply can still say something else that is wrong.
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
`-DtoolEval.groups=slowdown,help` asks only those groups, for a quick look. To use a hosted model instead, set
`AGENT_CHAT_MODEL=anthropic` and `ANTHROPIC_API_KEY` first (this is billed by the provider). The results are written to
`backend/target/tool-selection/` as `<label>.json` (every call and reply) and `<label>.md` (the summary and the misses).

## Results

Both columns count runs, three per request, with `qwen3.5:4b` on Ollama.

The results of INC-13b and INC-13c were measured before the demo was retold as an online store. The 14 requests about the
demo's services asked the same kinds of thing about its earlier story, in which a line failed and someone had to repair it.
They are described here in today's words, and their numbers are left as measured.

### Before skills (INC-13b, 2026-12-27)

Four built in tools and the status map's two.

| Requests | Right tools | Right tools and complete reply |
| --- | --- | --- |
| boards | 18/18 (100%) | 18/18 (100%) |
| one change | 26/33 (79%) | 26/33 (79%) |
| several changes | 13/18 (72%) | 13/18 (72%) |
| help | 9/9 (100%) | 9/9 (100%) |
| none | 12/12 (100%) | 12/12 (100%) |
| service data | 23/24 (96%) | 23/24 (96%) |
| slowdown | 10/18 (56%) | 10/18 (56%) |
| **all** | **111/132 (84%)** | **111/132 (84%)** |

There were 46 repeated calls. In most slowdown misses the assistant read what was wrong and never looked for a support engineer, and
some of those replies said a fix was under way or scheduled, which nothing had told it. Most other misses are extra
calls around `compose_board`.

### With one skill (INC-13c, 2026-12-27)

The same requests, model, and computer, with the Hosting capability's `investigate-slowdown` skill
([ADR-0035](../adr/0035-skills-only-from-trusted-capabilities.md)). In both tables the two columns are equal, so one is
shown.

| Requests | Before | With the skill |
| --- | --- | --- |
| boards | 18/18 (100%) | 18/18 (100%) |
| one change | 26/33 (79%) | 25/33 (76%) |
| several changes | 13/18 (72%) | 12/18 (67%) |
| help | 9/9 (100%) | 9/9 (100%) |
| none | 12/12 (100%) | 12/12 (100%) |
| service data | 23/24 (96%) | 24/24 (100%) |
| **slowdown** | **10/18 (56%)** | **16/18 (89%)** |
| **all** | 111/132 (84%) | 116/132 (88%) |

- **The skill was given in 15 runs,** the three of each of the five slowdown requests that have one of its words. Those went
  from 8 to 14 right. The sixth described the problem with none of the words, got no skill, and
  stayed at 2 of 3.
- **No other request got it,** so the differences in the other groups (101 of 114 before, 100 after) are the model varying
  from run to run. That is also a measure of how much it varies: single requests moved by up to 3 of 3.
- **Slowdown answers took longer:** 10.5 seconds on average instead of 7.3.
- **It is a small sample.** A difference this large in 18 runs would come up by chance about 6 times in 100 (Fisher's
  exact test, two sided), and three runs of one request are not independent, which makes the evidence weaker than that.
- **The replies still say things the data does not.** The skill asked for the engineer who could come first, so most replies
  offer the South engineer, who works in another area; one said they cover the affected area. Others call an engineer's next free
  slot a scheduled visit.

### With the skill reworded (INC-13c, 2026-12-27)

The replies above were the reason to reword the skill: pick the engineer for the slowdown's area, offer a sooner engineer only as
another option, and never call a free slot a booked visit. Only the slowdown requests were asked again, because no other
request gets the skill. The rewording was made after reading these requests' replies, so this is not an independent test.

| Slowdown requests | Before | First wording | Reworded |
| --- | --- | --- | --- |
| Right tools and complete reply, of 18 | 10 (56%) | 16 (89%) | 16 (89%) |
| Of the 15 runs with one of the skill's words: names the engineer who covers the area | 8 | 3 | 14 |
| Seconds on average, of 18 | 7.3 | 10.5 | 11.7 |

Four of the 15 reworded replies still make it sound as if an engineer is assigned or a visit is booked. The request that gets
no skill still produced both of the plain untruths: that engineers are already assigned, and that the South engineer covers the
affected area.

### The demo as an online store (2026-12-27)

The 14 reworded requests about the demo's services, with the reworded skill, on the same model and computer. The other
groups do not touch the demo's services and were not asked again. The requests changed, so this is a new starting point,
not a comparison with the tables above.

| Requests | Right tools | Right tools and complete reply |
| --- | --- | --- |
| service data | 24/24 (100%) | 24/24 (100%) |
| slowdown | 14/18 (78%) | 14/18 (78%) |
| **both** | **38/42 (90%)** | **38/42 (90%)** |

There were 9 repeated calls. Three of the four misses never looked for an engineer; two of those are the request that has
none of the skill's words ("pages take ages to load"). The fourth made an extra call without naming a data view.

### Writing in a gadget (INC-15a, 2026-12-27)

The six requests that ask for words in the board's Text gadget, with `update_gadget`:

| Requests | Right tools |
| --- | --- |
| write in a gadget | 18/18 (100%) |

- **There is no measurement from before.** Without the tool none of these could be right. Three requests like them, tried once
  each in the React host, all left the gadget's text as it was.
- **Right tools does not mean good words.** The score says that the gadget was written to, not that what it says is true.
- There were 3 repeated calls. Each run writes on the same board, so later runs read what earlier ones wrote.
- **These requests were written together with the tool,** and one instruction was reworded after trying three of them, so this
  is not an independent test.

The other board changes, asked again of the code from before `update_gadget` and of the version that was merged, on the same
day with the same model:

| Requests | Before | Merged |
| --- | --- | --- |
| one change | 26/33 (79%) | 31/33 (94%) |
| several changes | 13/18 (72%) | 14/18 (78%) |
| **both** | 39/51 (76%) | 45/51 (88%) |

- **The comparison was made to see that nothing got worse,** and it did not. With three runs a request, a difference of a few
  runs can be chance, so it does not show that these requests got better.
- **Versions in between did worse on some requests.** With the tool offered in every turn, or with every gadget's words and
  data in the board that is read, the model wrote in a gadget or answered a question where it should have added one. The rules
  that came of it (`WritingRequest`) were tried on these same requests, so this too is not an independent test.
- The groups that change no board were not asked again.

### Not measured

The seven tools from before INC-03b, and the three from INC-03b, were never measured. The INC-03 claim that fewer tools
help is still not shown.

The five capability requests (INC-20a) have not been run. Before INC-20a the assistant had no way to read the
capabilities, so they have no "before" result. They are right with `navigate_boards` alone; the request about what the
Billing service can give is also right with no tool, since the data views are in the system prompt.
