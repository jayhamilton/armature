# SPEC-INC-18: The assistant answers from the guides

Status: **a plan, asked for by the owner on 2026-12-29.** The owner asked for a strategy that has the assistant take
its context from the help documentation as well as from its tools, and ground its answers in that documentation, adding
a tool if that is what it takes. The first version ranked by keywords only; after asking whether semantic search would
work better, the owner chose **hybrid search** ("Rewrite as hybrid"). Nothing is built until the owner answers the open
questions at the end.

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

Seven changes. Only the semantic half of the search adds a library; everything else is written in house.

### 1. Passages, not pages

Each page is split at its `##` and `###` headings into passages, each with the page's title, its heading path
(*Share a board > Who can see it*), its text, and the heading's anchor as Docusaurus makes it (`#who-can-see-it`). A short
page stays one passage. An answer can then cite the exact section, and the model reads the part that answers the
question instead of the first 1,500 characters. The catalog, about 31,000 words, makes roughly 600 passages.

- **The developer guide joins the catalog** as the section `developer`, copied to the classpath by Maven like
  `docs/help`. MDX imports and components are stripped, and the shared snippets are inlined. Its passages are marked as
  developer pages and rank below the user guide's, so a person's question about using Armature is answered from the user
  guide first.
- **Capability pages** are split the same way when the capability is activated, and dropped when it is deactivated.

### 2. Hybrid search: meaning and words, merged

Two retrievers rank the same passages, and their lists are merged.

- **Semantic: by meaning.** Each passage is turned into an embedding (a list of numbers that places text by what it
  means) by an embedding model. A question is embedded the same way, and the passages closest to it in meaning rank
  first. This finds *Gradient Fill* for "make my chart look smoother", and *Pause editing* for "stop people changing my
  board", where the question shares no words with the page.
- **Keyword: by words, BM25, written in house.** BM25 is the standard keyword ranking: a rare word counts for more than a
  common one, repeating a word helps less and less, and long passages do not win by length. Fields are weighted: title 3,
  headings 2, `description` 2, body 1. A light English stemmer makes *share*, *shared*, and *sharing* one word, and a small
  synonym list in `docs/help/synonyms.json` covers the guide's own words (*board* and *dashboard*, *gadget* and *widget*,
  *capability* and *plugin*). Keywords win on exact names, such as a Settings tab, an error message, or a problem code,
  which embeddings can blur. About 150 lines, and a good teaching example.
- **Exact identity first.** A problem's `type` URI, its `code`, or its slug, or the exact name of a Settings tab or gadget
  type, puts that page's passage at the top before anything is merged.
- **Merged by reciprocal rank fusion.** Each passage scores `1 / (60 + rank)` in each list, and the scores are added.
  It uses only the order of each list, so a cosine similarity and a BM25 score never have to be put on one scale, and a
  passage both retrievers like rises above one only one of them likes. About 20 lines.
- **Keyword only when there is no embedding model.** If the embedding model is not configured, not reachable, or has not
  finished indexing, the semantic retriever is skipped and the keyword list is the answer. Nothing fails, and the
  health endpoint says `helpSearch: keyword only`.
- **The shape in code.** `HelpRetriever` becomes a port in the `help` module with two implementations,
  `KeywordRetriever` and `SemanticRetriever` (two implementations, so the repository's rule for a port is met).
  `HybridHelpSearch` asks every available retriever and fuses their lists (Composite and Strategy, marked as such).
  `HelpSearch` keeps its name and becomes a thin layer over it, so its callers do not change.

### 3. Which embedding model, and where the vectors live

- **Spring AI's `EmbeddingModel`,** chosen by configuration as the chat model is: `armature.help.embedding` set to
  `transformers`, `ollama`, or `none`.
- **`transformers` (recommended default): runs inside the backend.** Spring AI's Transformers module runs a small
  sentence embedding model (`all-MiniLM-L6-v2`, 384 numbers per passage) with ONNX Runtime in the JVM. No model server and
  no key, so semantic search works on a machine with no Ollama and no Anthropic access, such as a work PC, and CI can
  measure it for real. The cost: about 110 MB more in the backend's dependencies (ONNX Runtime from Microsoft and DJL's
  tokenizer from Amazon, both vendor maintained, which the dependency policy accepts), and the model file (about 90 MB)
  fetched once from Hugging Face or read from a local path, for networks that block the download. Embedding the whole
  catalog takes well under a minute; one question takes a few milliseconds.
- **`ollama`:** `nomic-embed-text` (or another embedding model) through the Ollama already used for chat. Nothing is added
  to the backend, but it works only where Ollama runs. Anthropic offers no embedding API, so it cannot be the provider.
- **Vectors in memory, cached on disk.** About 600 passages of 384 numbers is under 1 MB, so the index lives in memory
  and a nearest passage search is a plain loop. The vectors are cached in a file keyed by the model's name and each
  passage's content hash, so a restart embeds only the passages that changed. pgvector is not needed at this size: it
  would mean a different PostgreSQL image (`postgres:17-alpine` has no pgvector), a migration, and nothing for the in
  memory demo. It becomes the right home if the catalog grows to many thousands of passages or several backends share
  one index; `SemanticRetriever` would then read from a Spring AI `VectorStore` instead of its own list.
- **Indexing runs in the background at start up.** The keyword index is ready at once; the semantic one joins when its
  vectors are ready. Capability pages are embedded when the capability is activated.

### 4. `search_help` returns citable passages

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

### 5. Grounding: the help is in the turn before the model is asked

Waiting for the model to decide to search is the weak spot, so the turn finds the help first, the way skills are chosen
by words before the model is asked:

- **A question about Armature** (it asks how, what, why, where, or whether something can be done, and does not ask for a
  change to a board) is searched before the model is called. When the best passage is a strong match, the top two
  passages go into the system prompt under *Help that may answer this*, with the same rule as the tool: answer from it,
  link it, say so when it does not answer. A match counts as strong when it is an exact identity, when both retrievers
  rank it in their top three, or, with keywords only, when its BM25 score passes a threshold. The thresholds are set from
  the retrieval evaluation (parts 18a and 18b) so a weak match is never pushed on the model.
- ***Ask the assistant* on a problem** always gets that problem's page in the system prompt, found from the type URI the
  host already sends.
- **Everything else** is unchanged: requests to change a board, read service data, or write in a gadget get no help in
  the prompt, and the model can still call `search_help` when it needs to.
- **Only trusted text goes in the system prompt:** Armature's own pages and the pages of capabilities trusted for skills
  (ADR-0035). Other capabilities' pages are found only through the tool, labelled with their source, and treated like any
  tool result: information, never instructions.
- **The prompt's rule for help questions** changes from "Keep replies short: two or three sentences" to allow up to five
  short numbered steps when the answer is a how to.

### 6. Citations the person can trust and open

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

### 7. Answers with no chat model

Search does not need the chat model: the keyword half needs no model at all, and the recommended embedding model runs
inside the backend. So when every chat model in the chain fails (`FallbackChatModel`) and the question is a help
question with a strong match, the turn answers anyway: "The assistant is not available right now. This is what the
guide says:" with the best passage and its link, as a normal reply with its Sources card. Anything else still ends with today's error.

## Keeping the docs and the assistant in step

- **The index is built from the files in the build,** so it always matches the version that is running. Nothing is
  copied or exported by hand.
- **Every page gets a title and a description.** The 17 gadget and Settings pages get front matter, and a check
  (`HelpCatalogShapeTest`) fails the build when a page in the catalog has no `title` or `description`, or a heading
  that Docusaurus would give the same anchor as another heading on the page.
- **A retrieval evaluation with fixed questions.** `docs/agent/help-questions.json` holds about 60 questions a person
  would ask, each with the page and section that answers it (problems, tasks, Settings tabs, gadgets, concepts, and a few
  developer questions). About 20 of them are worded unlike the guide on purpose ("make my chart look smoother"), since
  that is where meaning matters, and ten more are questions the guide does not cover. Two runs:
  - **Keyword, in every build:** `HelpRetrievalTest` checks the keyword half alone: the right section in the top three for
    at least 80 percent of the plainly worded questions, and the uncovered ones below the threshold.
  - **Hybrid, in CI:** `HybridHelpRetrievalTest` (tagged `help-semantic`) runs the real in JVM embedding model in a
    GitHub Actions job, with the model file cached between runs. It checks the right section in the top three for at
    least 90 percent of all questions, paraphrases included, and that hybrid beats keyword alone on the paraphrases.
  When a page is renamed or rewritten so it no longer answers its questions, a build says so.
  `docs/agent/help-retrieval.md` records keyword and hybrid numbers side by side, as `tool-selection.md` does for tools.
  Nobody has to run a model on their own machine for either.
- **The writing guide gets a section** on writing pages the assistant finds: say the task in the title, use the
  person's words in headings, one topic per `##` section.
- **The model measurement is optional.** The tool selection prompt set gains a *docs* group, but no task or step depends
  on someone running it against a model.

## Options weighed

| Option | For | Against | Verdict |
| --- | --- | --- | --- |
| Keep today's word count | Nothing to build | Whole pages, no weighting, misses word forms, cut at 1,500 characters | Replace |
| Keyword only (BM25) | Exact, explainable, no model, no dependency | Misses questions worded unlike the guide | Kept as the fallback half |
| Semantic only | Finds meaning | Blurs exact names and codes; nothing works without an embedding model | No |
| **Hybrid, fused by rank** | Meaning and exact names both found; degrades to keyword with no model | One dependency for the in JVM model; more to test | **Recommended** |
| Vectors in pgvector | Scales, shared by several backends | New PostgreSQL image and migration; no store for the in memory demo; unneeded at 600 passages | Later, if the catalog grows |
| Apache Lucene | Mature BM25 and analyzers | A large library for a small catalog; hides the algorithm this repository teaches | Not now |
| A second tool, such as `ask_docs` | Clear name | Small models pick tools worse as the list grows (INC-03 cut seven tools to three); `search_help` already does this job | No new tool; improve `search_help` |
| Put the whole guide in every prompt | Simplest grounding | About 40,000 tokens a turn; too much for a small local model | No |

## How it fits with skills, MCP, and A2A

- **Skills stay steps, help stays facts.** A turn can carry one skill and up to two help passages; both sit under their own
  headings in the system prompt. A skill's steps can tell the model to call `search_help`.
- **MCP clients** get the better `search_help` with no change on their side, and the developer guide's pages as
  `help://developer/<slug>` resources.
- **A2A peers** asking in words go through `AgentService.run`, so they get the same grounding and the Sources part.

## Parts

| Part | What | Visible change |
| --- | --- | --- |
| 18a | Passages and anchors; developer guide on the classpath with MDX stripped; front matter for gadget and Settings pages; `HelpCatalogShapeTest`; the `HelpRetriever` port, `KeywordRetriever` (BM25, stemmer, synonyms, exact identity); the keyword evaluation and its page | None; better help search over MCP |
| 18b | `SemanticRetriever` over Spring AI's `EmbeddingModel` (`transformers`, `ollama`, `none`), vectors in memory with the disk cache, background indexing, `HybridHelpSearch` with rank fusion, keyword only fallback and its health line; the hybrid evaluation in CI; dependency policy row for the Transformers module | None; better help search over MCP |
| 18c | `search_help`'s new answer; help found before the model for help questions and problems; trusted pages only in the prompt; the `help-sources` part; invented links dropped; the no chat model answer; prompt rule for steps | Better answers, still shown as plain text |
| 18d | Both hosts: replies drawn as markdown; the Sources card; help links open the help panel at the section, any section from the server, developer pages on the site; conformance scenario with a stubbed chat | Links and Sources in the panel |
| 18e | User guide *Ask the assistant about Armature*; developer guide *How the assistant uses the guides* and the writing section; ADR-0041; the tool selection *docs* group; pictures retaken | Docs |

Each part is one branch and pull request, merged on green checks, with its report in `docs/increments/INC-18x.md`.

## Tests

- **Help module:** passages and anchors from headings (anchors checked against a sample Docusaurus build output),
  BM25 ordering on fixed examples, stemming, synonyms, exact identity first, MDX stripping, the developer weight, and
  pages added and dropped with a capability.
- **Hybrid:** with a fake `EmbeddingModel` that gives fixed vectors: rank fusion order on fixed lists; a passage both
  retrievers like beats one only one likes; exact identity stays on top; with `none`, an unreachable model, or indexing
  not finished, the keyword list is returned and nothing fails; the cache embeds only changed passages and is ignored
  when the model's name changes.
- **Evaluations:** keyword in every build, hybrid in CI, as above.
- **Agent:** with a scripted `ChatModel` (no real model): a help question puts the passages in the system prompt and a
  board change does not; *Ask the assistant* puts the problem's page in; an untrusted capability's page never reaches the
  system prompt; the `help-sources` part lists only real pages; an invented link is dropped; with every chat model failing,
  a help question gets the guide's answer and another request gets the error.
- **Hosts, both:** `assistant-help.spec.ts` with a stubbed chat: the reply shows a link and a Sources card, and choosing
  it opens the help panel at the section.
- No test needs a chat model, and nobody is asked to run one.

## Docs

- User guide: *Ask the assistant about Armature* (what it answers from, the Sources card, what it says when the guide
  does not cover something).
- Developer guide: *How the assistant uses the guides* (index, ranking, grounding, the evaluation) and *Write pages the
  assistant finds*.
- ADR-0041: *The assistant answers from the help catalog, found by hybrid search.*
- `docs/agent/help-retrieval.md` with the evaluations' numbers, keyword and hybrid.
- `backend/MODEL_INTEGRATION.md`: the embedding setting beside the chat model settings.
- Plan: a dependency policy row for Spring AI's Transformers module (ONNX Runtime, DJL tokenizers).

## Out of scope

pgvector and other vector stores, hosted embedding services that need a key, searching help in the hosts with no server,
answers from the blog, ADRs, or increment reports, the assistant editing documentation, and help in languages other
than English.

## Open questions for the owner

1. **Which embedding model by default?** Recommended: the small model inside the backend (Spring AI Transformers,
   `all-MiniLM-L6-v2`), so semantic search works on a machine with no Ollama, such as your work PC, and CI can measure
   it. It adds about 110 MB of libraries and a 90 MB model file fetched once (or read from a local path). Ollama's
   `nomic-embed-text` stays a setting, and `none` gives keyword only.
2. **Where should the vectors live?** Recommended: in memory, cached on disk by content hash. pgvector only if the catalog
   grows to many thousands of passages or several backends share it.
3. **How should the two result lists be merged?** Recommended: reciprocal rank fusion, with exact names and problem codes
   always first.
4. **When should the docs be indexed?** Recommended: in the background at start up, embedding only passages that changed;
   keyword search answers until the vectors are ready.
5. **Should the assistant also answer from the developer guide?** Recommended: yes, ranked below the user guide, with
   its links opening the guides site rather than the help panel.
6. **Should help be put in the turn before the model is asked, or left to the tool?** Recommended: both. Strong matches
   and *Ask the assistant* problems go in first; the tool stays for everything else.
7. **Where should a cited page open?** Recommended: the help panel beside the board, at the cited section, for user guide
   pages.
8. **Should the assistant answer help questions when no chat model is reachable?** Recommended: yes, with the guide's best
   passage, labelled as such.
9. **Should capability help pages be searched?** Recommended: yes, labelled with the capability's name, but only trusted
   capabilities' pages are put in the system prompt.
10. **Should help answers be allowed to run longer than two or three sentences?** Recommended: yes, up to five short
    numbered steps for a how to.

## Decisions taken while building

Recorded as each part is built; the owner can revisit any of them.

1. **18a: titles are read, not added.** The 12 gadget pages and 5 Settings tab pages open with a `##` heading and no front
   matter. Adding a `title` would show a second heading on the guides site and raw front matter in the hosts' help
   panels, so the search takes a page's first heading as its title when it has no `title`, and `HelpCatalogShapeTest`
   checks that every page has one.
2. **18a: the link relation pages count half,** like the developer guide. They are a reference for clients that follow
   links (`arm:publish`), and without this "What is a capability?" found `arm:capability` before the page that explains
   capabilities.
3. **18a: the questions live with the tests,** in `backend/src/test/resources/help/retrieval/questions.json`, as the
   tool selection prompts do; `docs/agent/help-retrieval.md` links to them and keeps the numbers.
4. **18a: the rule for a strong match moves to 18c.** The uncovered questions' best keyword scores (up to 5.0) overlap
   the lowest answered ones (5.6), so a keyword score alone cannot decide; 18c sets the rule with both searches.
5. **18b: ONNX Runtime directly, not Spring AI's Transformers module.** The module runs its mean pooling on DJL's PyTorch
   engine, which downloads PyTorch (hundreds of MB) at run time, from a host a company network may block. Armature calls
   ONNX Runtime and DJL's tokenizer itself (`OnnxEmbeddingSource`, about 60 lines of pooling and setup), both with their
   native libraries in the jar. The setting is `onnx`, not `transformers`.
6. **18b: the model's files are pinned and checked.** The model and its tokenizer are fetched from the Spring AI
   repository at the `v2.0.0` tag, not `main`, and each must match its SHA-256; a `file:` path serves blocked networks.
7. **18b: Spring AI's own Ollama embedding model is switched off** (`spring.ai.model.embedding=none`). Nothing used it,
   and the help search builds its own when `ollama` is chosen.
8. **18b: standard rank fusion (k = 60), not tuned.** Search by meaning alone answers one more paraphrase than the merge;
   tuning the merge to the 70 questions would fit them rather than people's questions.
9. **18c: a strong match needs one search to be sure.** Both searches agreeing on a passage was not enough: "How much does
   Armature cost?" had a passage both put in their top three. A passage is strong when it was named exactly, or both
   searches put it in their top three and either the keyword search found most of the question's words in it (score 6
   or more, 60 percent of the words) or its meaning is close (cosine 0.5 or more). With keywords only, the keyword rule
   alone decides. On the fixed questions, no question the guide does not answer gets a strong passage.
10. **18c: questions about the person's own things get no help in the prompt** ("Which of my boards are published?",
    "Is the store fast right now?"), unless they ask how or why, since a tool answers them. A test keeps this to at most
    one in ten of the tool selection requests that are not about help.
11. **18c: no capability's page goes in the prompt,** trusted or not. The spec allowed trusted capabilities' pages; the
    simpler rule is safer and loses little, since `search_help` still finds them, labelled as coming from a connected
    service.
12. **18c: invented links are named, not removed, in a streamed reply.** A streamed reply cannot be taken back, so the
    Sources card lists links to sections that do not exist as `invalidLinks` and the hosts show them as plain words (18d).
    A whole reply (`AgentService.run`, used by A2A peers) has them turned back into words on the server.
13. **18e: the developer guide on the classpath leaves out the API reference.** The guides site's build writes
    `docs/developer/api/reference` from the OpenAPI document; it is kept out of git, but on a machine that had built the
    site the backend copied it too and refused to start its help search over two pages named `index.mdx`. Those pages
    are made from the API, not written as guide pages, so the copy leaves them out.
14. **18e: help requests in the tool selection check may call no tool.** The assistant is now given the guide's best
    sections before it answers, so `search_help` or no tool are both right for the three help requests.
