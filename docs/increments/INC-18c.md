# INC-18c: Answers grounded in the guides

Spec: [`.work/specs/SPEC-INC-18.md`](../../.work/specs/SPEC-INC-18.md). Branch: `inc/18c-grounded-answers`.

## 1. Goal and vision link

**Ask instead of hunt** (SPEC-INC-18): the assistant answers questions about Armature from the guide's sections, links
them, and says so when the guide does not cover something. This part makes the assistant use the hybrid search of 18a
and 18b. The hosts show the result as plain text until 18d.

## 2. What was built

- **`search_help` answers with sections.** Same name and argument, so MCP clients and the tool selection set are not
  disturbed. It returns up to four passages, each with its title, its place (*Share a board > Steps*), its guide, its
  link (`/help/tasks/share-a-board#steps`), its source, and up to 1,200 characters, and tells the model to answer only
  from them, link the one it used as `[title](href)`, and say when none answers.
- **Help before the model is asked** (`HelpQuestion`). *Ask the assistant* on a problem puts that problem's whole page
  in the system prompt, found from the type URI the host sends. A question that is not a request to write in a gadget,
  about the person's own things, or covered by a skill gets up to two *strong* passages under *Help that may answer
  this*. Nothing weak is given; everything else is as before.
- **Strong matches** (`HelpRetriever.Ranked.strong`, `HelpSearch.strong`): named exactly; or in both searches' top three
  with one of them sure (most of the question's words, or a close meaning); or, with keywords only, most of the words and
  a high score. Capability pages are never put in the prompt.
- **The Sources card** (`help-sources`, a new `component` part): the sections the reply links, the ones it was given but
  did not link (*read*), and `invalidLinks`, links to sections the catalog does not have, which the hosts will show as
  words. Every entry comes from the catalog, whatever the model wrote.
- **A whole reply** (`AgentService.run`, used by A2A peers) has links to missing sections turned back into words, and
  carries the Sources card in its parts.
- **Answers with no chat model.** When every model fails before any text and the turn was given help, the reply is
  "The assistant is not available right now. This is what the guide says:" with the first section and its link, and the
  Sources card; the run finishes rather than failing. Anything else still ends with the error.
- **The prompt:** `search_help`'s line says what it searches and how to cite; how to answers may be five short
  numbered steps.
- **Measured:** the retrieval evaluations now count how often the first passage is strong and right, strong and wrong,
  and strong for a question the guide does not answer (must be none).

## 3. Diagrams changed

- `docs/architecture/modules/module-agent.adoc` (generated): the agent module now uses `HelpSearch` from AgentService too.

The OpenAPI description is unchanged: the chat's parts are streamed events, not part of it.

## 4. Decisions

Recorded in the spec's *Decisions taken while building*, 9 to 12: a strong match needs one search to be sure; no help in
the prompt for questions about the person's own things; no capability's page in the prompt; invented links named in a
streamed reply and removed in a whole one.

## 5. Evidence

- Strong first passages on the fixed questions: keywords alone 46 right and 11 wrong; keywords and meaning 45 right and
  8 wrong. None for the ten questions the guide does not answer, either way. "Wrong" counts a strong first passage that
  is not the one the question names; most of those are a near section, such as a problem page on the same subject.
- `HelpGroundingTest` (scripted model, no real one): a help question gets the guide before the model is asked and a
  board change or an uncovered question does not; *Ask the assistant* gets the problem's whole page; the Sources card
  lists real sections and names a link to a missing one; a whole reply loses that link; with every model failing, a help
  question is answered from the guide and a board change ends in an error; at most one in ten of the tool selection
  requests that are not about help is given help (today 1 of 47).
- `AgentToolsTest`: `search_help` answers with sections and links.
- The backend suite passes locally.

## 6. Not done and why

- The hosts still show replies as plain text, with no Sources card: 18d.
- Whether a small model now answers help questions better than before is not measured: that needs a model run, which
  nobody is asked to do. The tool selection evaluation's *help* requests can show it when someone runs it.

## 7. Next part's entry criteria

18b merged.
