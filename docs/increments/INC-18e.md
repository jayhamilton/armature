# INC-18e: The guides say how the assistant answers from them

Spec: [`.work/specs/SPEC-INC-18.md`](../../.work/specs/SPEC-INC-18.md). Branch: `inc/18e-docs`.

## 1. Goal and vision link

**Ask instead of hunt** (SPEC-INC-18): 18a to 18d made the assistant find the guides' sections, answer from them, and
show them. This part tells people and developers how, and records the decision.

## 2. What was built

- **User guide:** a task page, *Ask the assistant about Armature* (`docs/help/tasks/ask-about-armature.md`), in the
  assistant group: how to ask, read the answer, and open its sections, and what happens when the guide does not cover a
  question or no model answers. *Ask the assistant* and *The assistant* point to it and mention the Sources card and the
  answer with no model.
- **Developer guide:** *The assistant and the guides* under Architecture: passages, the two searches and how they are
  merged, the strong match rule, its settings, what the model is given, what the person sees, and how to write pages the
  assistant finds. *Backend modules* links it from the `help` module.
- **ADR-0041:** the assistant answers from the help catalog, found by hybrid search.
- **A guide picture,** `ask-about-armature.png`, taken by the Doc pictures workflow from the running app with a scripted
  reply (`helpReply` in `web/conformance/guide/support.ts`).
- **Tool selection check:** the three help requests are right with `search_help` or with no tool, since the assistant is
  now given the guide's best sections before it answers (spec decision 14).
- **Fix:** the backend no longer copies the guides site's generated API reference onto its classpath with the developer
  guide (spec decision 13).

## 3. Diagrams changed

None.

## 4. Decisions

Spec decisions 13 and 14.

## 5. Evidence

- The guides site builds with the new pages.
- Backend help tests pass. The question set was run again with the two new pages: the merged search the app uses is
  unchanged (plain 94 percent, paraphrase 70 percent, no strong passage for an uncovered question); keywords alone lost
  one paraphrase (`docs/agent/help-retrieval.md`).
- The picture comes from the `pictures/ask-about-armature` branch's Doc pictures run.

## 6. Not done and why

- The tool selection check against a model was not run here; it needs Ollama, and the change only widens what counts as
  right.

## 7. Next part's entry criteria

18d merged. This is the last part of SPEC-INC-18.
