# SPEC-INC-18: The assistant answers from the guides

Status: **a plan, asked for by the owner on 2026-12-29.** The owner asked for a strategy that has the assistant take
its context from the help documentation as well as from its tools, and ground its answers in that documentation, adding
a tool if that is what it takes. Nothing is built until the owner answers the open questions at the end.

## Goal and vision outcome

**Ask instead of hunt.** A person asks the assistant how something works, what a setting does, or why something was
refused, and gets a short answer taken from the user guide, with a link that opens the exact section in the help panel.
When the guide does not cover it, the assistant says so instead of guessing. The same answers reach MCP clients and A2A
peers, and a question about the guide still gets an answer when no model is reachable.

## How the assistant finds help today

- **There is already a help tool.** `search_help` (INC-03b, `AgentTools`) is one of the assistant's five tools and is
  offered over MCP too. The system prompt tells the model to use it for errors, refusals, and how things work, and to
  cite the page's href.
- **It ranks whole pages by counting words.** `HelpSearch` drops common words, then scores each page by how many of the
  question's words appear in it, three points for the title or slug and one for the body. It returns the top three pages,
  each cut at its first 1,500 characters. A word that appears forty times counts the same as one that appears once, a
  rare word counts the same as a common one, and "sharing" does not match "share".
- **What it searches:** the catalog `HelpCatalog` serves, which is `docs/help` (112 pages: concepts 13, gadgets 12,
  problems 29, relations 29, settings 5, tasks 23) plus the help pages capabilities contribute. The developer guide
  (`docs/developer`, 19 pages) is not in it. The 12 gadget pages and the 5 Settings tab pages have no `title` or
  `description` in their front matter, so they score only on their slug and body.
- **Citations are plain text.** Both hosts draw the reply as one paragraph of plain text, so `/help/tasks/share-a-board`
  shows as characters, not a link, and nothing checks that the page the model names exists.
- **Grounding is up to the model.** Nothing makes the model call `search_help` before it answers a question about
  Armature; a small model often answers from what it already believes. *Ask the assistant* on a problem sends the problem's
  type URI, and the model has to search for the page itself.
- **Help elsewhere:** every page is also an MCP resource (`help://<section>/<slug>`), and `/help/<section>/<slug>` serves
  it as markdown or JSON. The hosts' help panel shows gadget and Settings pages from their own copies, and capability pages
  from the server.
- **Skills** (INC-13) are steps a trusted capability gives the assistant, chosen by the request's words before the model
  is asked. They add know how about a service, not documentation.

## What this plan changes

Five changes, each small, and none needs a new library.

### 1. A better index over the same catalog

- **Passages, not pages.** Each page is split at its `##` and `###` headings into passages, each with the page's title,
  its heading path (*Share a board > Who can see it*), its text, and the heading's anchor as Docusaurus makes it
  (`#who-can-see-it`). A short page stays one passage. An answer can then cite the exact section, and the model reads the
  part that answers the question instead of the first 1,500 characters.
- **BM25 ranking, written in house** as `HelpIndex` in the `help` module. BM25 is the standard keyword ranking: a rare
  word counts for more than a common one, repeating a word helps less and less, and long passages do not win by length.
  Fields are weighted: title 3, headings 2, `description` 2, body 1. A light English stemmer makes *share*, *shared*,
  and *sharing* one word, and a small synonym list in `docs/help/synonyms.json` covers the guide's own words
  (*board* and *dashboard*, *gadget* and *widget*, *capability* and *plugin*). It is about 150 lines, easy to read, and
  a good teaching example. `HelpSearch` keeps its name and becomes a thin layer over the index, so its callers do not
  change.
- **Problems by identity.** A problem's `type` URI, its `code`, or its slug in the question finds that problem's page
  first, as today's search does for codes.
- **Built at start up,** in memory, from the classpath. The catalog is about 31,000 words, so this takes milliseconds.
  The index is built again when capabilities' help changes (on the capability activation and deactivation events), so a
  capability's pages are searchable while it is active.
- **The developer guide joins the catalog** as the section `developer`, copied to the classpath by Maven like `docs/help`.
  MDX imports and components are stripped, and the shared snippets are inlined. Its passages are marked as developer
  pages and weigh half as much, so a person's question about using Armature is answered from the user guide first.

### 2. `search_help` returns citable passages

The tool keeps its name and its one argument, so MCP clients and the tool selection measurements are not disturbed.
Its answer changes:

```json
{
  "passages": [
    {
      "title": "Share a board",
      "section": "Who can see it",
      "guide": "user",
      "href": "/help/tasks/share-a-board#who-can-see-it",
      "source": "Armature",
      "text": "Viewers can open the board and its gadgets ..."
    }
  ],
  "cite": "Answer only from these passages. Link the one you used as [title](href). If none answers the question, say the guide does not cover it."
}
```

At most four passages, at most 1,200 characters each, in rank order. Passages from a capability carry that capability's
name in `source`.

### 3. Grounding: the help is in the turn before the model is asked

Waiting for the model to decide to search is the weak spot, so the turn finds the help first, the way skills are chosen
by words before the model is asked:

- **A question about Armature** (it asks how, what, why, where, or whether something can be done, and does not ask for a
  change to a board) is searched before the model is called. When the best passage scores above a threshold, the top two
  passages go into the system prompt under *Help that may answer this*, with the same rule as the tool: answer from it,
  link it, say so when it does not answer. The threshold is set from the retrieval evaluation (part 18a) so a weak match is
  never pushed on the model.
- ***Ask the assistant* on a problem** always gets that problem's page in the system prompt, found from the type URI the
  host already sends.
- **Everything else** is unchanged: requests to change a board, read service data, or write in a gadget get no help in
  the prompt, and the model can still call `search_help` when it needs to.
- **Only trusted text goes in the system prompt:** Armature's own pages and the pages of capabilities trusted for skills
  (ADR-0035). Other capabilities' pages are found only through the tool, labelled with their source, and treated like any
  tool result: information, never instructions.
- **The prompt's rule for help questions** changes from "Keep replies short: two or three sentences" to allow up to five
  short numbered steps when the answer is a how to.

### 4. Citations the person can trust and open

- **A Sources card under the reply.** The turn records a `component` part, `help-sources`, listing the passages the reply
  links to. The list comes from the server, so it is always a real page, even if the model writes the link wrong.
- **Links the model invents are dropped.** Before the reply ends, a `/help/` link in it that names no page in the catalog
  is turned back into plain text, and the server logs it.
- **The hosts draw the reply as markdown,** with the same `renderMarkdown` and sanitizing the help panel uses, so links,
  bold, and numbered steps show.
- **A help link opens in the help panel,** at its section, next to the board, for any catalog page. The panel already
  shows gadget, Settings, and capability pages; it learns to load any other section from the server's
  `/help/<section>/<slug>`. A developer guide link opens the guides site in a new tab instead, since that guide is for
  people building on Armature, not people using a board.

### 5. Answers with no model

When every model in the chain fails (`FallbackChatModel`) and the question is a help question with a match above the
threshold, the turn answers anyway: "The assistant is not available right now. This is what the guide says:" with the
best passage and its link, as a normal reply with its Sources card. Anything else still ends with today's error.

## Keeping the docs and the assistant in step

- **The index is built from the files in the build,** so it always matches the version that is running. Nothing is
  copied or exported by hand.
- **Every page gets a title and a description.** The 17 gadget and Settings pages get front matter, and a check
  (`HelpCatalogShapeTest`) fails the build when a page in the catalog has no `title` or `description`, or a heading
  that Docusaurus would give the same anchor as another heading on the page.
- **A retrieval evaluation that runs in every build, with no model.** `docs/agent/help-questions.json` holds about 60
  questions a person would ask, each with the page and section that answers it (problems, tasks, Settings tabs, gadgets,
  concepts, and a few developer questions), plus ten questions the guide does not cover. `HelpRetrievalTest` checks that
  the right section is in the top three for at least 90 percent of them, and that the uncovered ones fall below the
  threshold. When a page is renamed or rewritten so it no longer answers its questions, the build says so.
  `docs/agent/help-retrieval.md` records the numbers, as `tool-selection.md` does for tools.
- **The writing guide gets a section** on writing pages the assistant finds: say the task in the title, use the
  person's words in headings, one topic per `##` section.
- **The model measurement is optional.** The tool selection prompt set gains a *docs* group, but no task or step depends
  on someone running it against a model.

## Options weighed

| Option | For | Against | Verdict |
| --- | --- | --- | --- |
| Keep today's word count | Nothing to build | Whole pages, no weighting, misses word forms, cut at 1,500 characters | Replace |
| **BM25 over passages, in house** | Exact and explainable, runs anywhere with no model, no new dependency, testable in every build, teaching value | Misses a question worded very differently from the guide (eased by stemming and synonyms) | **Recommended** |
| Embeddings in pgvector | Finds meaning, not just words | Needs an embedding model running for every index build and every question; Anthropic offers no embedding API, so it means Ollama; the in memory demo has no pgvector; hard to explain why a passage was chosen | Later, if the evaluation shows misses BM25 cannot fix |
| Apache Lucene | Mature BM25 and analyzers | A large library for a 31,000 word catalog; hides the algorithm this repository wants to teach | Not now |
| PostgreSQL full text search | Already in the stack | Ties help to the database; the in memory adapter would have no search | Not now |
| A second tool, such as `ask_docs` | Clear name | Small models pick tools worse as the list grows (INC-03 cut seven tools to three); `search_help` already does this job | No new tool; improve `search_help` |
| Put the whole guide in every prompt | Simplest grounding | About 40,000 tokens a turn; too much for a small local model | No |

If embeddings are wanted later, `HelpIndex` becomes a port with BM25 as one implementation and a hybrid ranker as the
second, which is when the repository's rule allows a port.

## How it fits with skills, MCP, and A2A

- **Skills stay steps, help stays facts.** A turn can carry one skill and up to two help passages; both sit under their own
  headings in the system prompt. A skill's steps can tell the model to call `search_help`.
- **MCP clients** get the better `search_help` with no change on their side, and the developer guide's pages as
  `help://developer/<slug>` resources.
- **A2A peers** asking in words go through `AgentService.run`, so they get the same grounding and the Sources part.

## Parts

| Part | What | Visible change |
| --- | --- | --- |
| 18a | `HelpIndex` (passages, anchors, BM25, stemmer, synonyms); developer guide on the classpath with MDX stripped; front matter for gadget and Settings pages; `HelpCatalogShapeTest`; the retrieval evaluation and its page | None; better help search over MCP |
| 18b | `search_help`'s new answer; help found before the model for help questions and problems; trusted pages only in the prompt; the `help-sources` part; invented links dropped; the no model answer; prompt rule for steps | Better answers, still shown as plain text |
| 18c | Both hosts: replies drawn as markdown; the Sources card; help links open the help panel at the section, any section from the server, developer pages on the site; conformance scenario with a stubbed chat | Links and Sources in the panel |
| 18d | User guide *Ask the assistant about Armature*; developer guide *How the assistant uses the guides* and the writing section; ADR-0041; the tool selection *docs* group; pictures retaken | Docs |

Each part is one branch and pull request, merged on green checks, with its report in `docs/increments/INC-18x.md`.

## Tests

- **Help module:** passages and anchors from headings (anchors checked against a sample Docusaurus build output),
  BM25 ordering on fixed examples, stemming, synonyms, problems found by type URI and code, MDX stripping, the
  developer weight, the rebuild when a capability's pages change, and the retrieval evaluation.
- **Agent:** with a scripted `ChatModel` (no real model): a help question puts the passages in the system prompt and a
  board change does not; *Ask the assistant* puts the problem's page in; an untrusted capability's page never reaches the
  system prompt; the `help-sources` part lists only real pages; an invented link is dropped; with every model failing, a
  help question gets the guide's answer and another request gets the error.
- **Hosts, both:** `assistant-help.spec.ts` with a stubbed chat: the reply shows a link and a Sources card, and choosing
  it opens the help panel at the section.
- No test needs a model, and nobody is asked to run one.

## Docs

- User guide: *Ask the assistant about Armature* (what it answers from, the Sources card, what it says when the guide
  does not cover something).
- Developer guide: *How the assistant uses the guides* (index, ranking, grounding, the evaluation) and *Write pages the
  assistant finds*.
- ADR-0041: *The assistant answers from the help catalog, ranked by keywords.*
- `docs/agent/help-retrieval.md` with the evaluation's numbers.

## Out of scope

Embeddings and a vector store, searching help in the hosts with no server, answers from the blog, ADRs, or increment
reports, the assistant editing documentation, and help in languages other than English.

## Open questions for the owner

1. **Should the assistant also answer from the developer guide?** Recommended: yes, ranked below the user guide, with
   its links opening the guides site rather than the help panel.
2. **Should help be put in the turn before the model is asked, or left to the tool?** Recommended: both. Strong matches
   and *Ask the assistant* problems go in first; the tool stays for everything else.
3. **Keyword ranking now, or embeddings?** Recommended: keyword (BM25) now. It needs no model, and the evaluation will show
   whether embeddings are worth adding.
4. **Where should a cited page open?** Recommended: the help panel beside the board, at the cited section, for user guide
   pages.
5. **Should the assistant answer help questions when no model is reachable?** Recommended: yes, with the guide's best
   passage, labelled as such.
6. **Should help be searchable in the browser when the server is not there?** Recommended: not now. The hosts would need
   their own copy of the index, and today's offline panel already shows gadget and Settings help.
7. **Should capability help pages be searched?** Recommended: yes, labelled with the capability's name, but only trusted
   capabilities' pages are put in the system prompt.
8. **Should help answers be allowed to run longer than two or three sentences?** Recommended: yes, up to five short
   numbered steps for a how to.
