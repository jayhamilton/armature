# INC-18a: Help passages and keyword search

Spec: [`.work/specs/SPEC-INC-18.md`](../../.work/specs/SPEC-INC-18.md). Branch: `inc/18a-help-passages`.

## 1. Goal and vision link

**Ask instead of hunt** (SPEC-INC-18): the assistant should answer questions about Armature from the section of the
guide that covers them. This part builds the search's ground with no visible change: the guides as citable passages,
the developer guide in the catalog, and the keyword half of the hybrid search, measured.

## 2. What was built

- **Passages.** `HelpPassages` splits every help page at its `##` and `###` headings into `HelpPassage`s, each with its
  page's title, its heading path, the page's description on its opening, and the id the guides site gives its heading,
  so `/help/tasks/share-a-board#rules` names one section. Code blocks are left whole; *Related topics* and *See also*
  sections are left out. The two guides make 378 passages.
- **Site ids.** `Anchors` gives a heading the same id as Docusaurus does (`github-slugger`: words in lower case,
  punctuation removed, spaces as hyphens, a repeated heading numbered, `{#id}` honored). All 228 headings in the two
  guides were checked against `github-slugger` 2 and match.
- **The developer guide in the catalog.** Maven copies `docs/developer` to the classpath; `DeveloperGuideCatalog` serves
  its 19 pages in the section `developer` by file name, keeps each page's place on the site as `path` in its front
  matter, and reads MDX as markdown (`MdxText`): shared snippets are put in place, imports and tag-only lines go. The
  composite catalog includes it, so `/help/developer/<slug>` and the MCP resources `help://developer/<slug>` work.
- **The retriever port.** `HelpRetriever` (`retrieve(question, limit)` giving ranked passages). Its first
  implementation, `KeywordRetriever`, ranks by BM25 written in house: title words count 3, heading and description words
  2, text 1; a light `EnglishStemmer`; the guide's synonyms in `docs/help/synonyms.json` (*dashboard* is *board*,
  *widget* is *gadget*, *plugin* is *capability*). A problem's type URI or code, a Settings tab ("the Endpoints tab"), or
  a gadget type ("the bar chart gadget") named in the question puts that page first. The index is built on first use and
  again when the catalog's pages change, as when a capability is activated.
- **`HelpSearch`** keeps its name and its `search(question, limit)` (pages, for today's `search_help`), and adds
  `passages(question, limit)`. The repository's pages are now read from the classpath once, not on every search.
- **The keyword evaluation.** 80 fixed questions (50 plain, 20 paraphrased, 10 the guide does not answer) and
  `HelpRetrievalTest`, which runs in every build with no model; numbers in
  [`docs/agent/help-retrieval.md`](../agent/help-retrieval.md).

## 3. Diagrams changed

- `docs/architecture/modules/module-help.adoc` (generated): the `HelpRetriever` port and the `HelpPassage` value type.
- `docs/architecture/modules/module-identity.adoc` (generated): the run also caught up the Appearance types from INC-17c,
  which that part's run had not written.

## 4. Decisions

Recorded in the spec's *Decisions taken while building*: titles are read from a page's first heading rather than added
as front matter; the link relation pages count half, like the developer guide; the questions live with the tests; the
rule for a strong match moves to 18c. One test changed its expectation: "Why can't I change this board? It is locked."
now finds *Board states* first and the *board-read-only* problem page third, where it used to find the problem page
first; both answer it, and the exact problem still comes first when its type or code is named.

## 5. Evidence

- Keyword search: 47 of 50 plain questions (94%) and 12 of 20 paraphrased ones (60%) answered in the top three.
- New tests: `AnchorsTest`, `EnglishStemmerTest`, `HelpPassagesTest`, `DeveloperGuideCatalogTest`,
  `KeywordRetrieverTest` (exact names first, word forms and synonyms, user guide before developer guide, a capability's
  pages found while it contributes them), `HelpCatalogShapeTest`, `HelpRetrievalTest`, and the developer guide over
  `/help` in `HelpApiTest`. The backend suite passes locally (622 tests).
- No test needs a model.

## 6. Not done and why

- Search by meaning and merging the two lists: 18b.
- `search_help` still answers with whole pages; citable passages, help in the turn, and the Sources card are 18c.

## 7. Next part's entry criteria

None: 18b adds `SemanticRetriever` behind the same port.
