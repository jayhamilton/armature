# Help retrieval accuracy

The assistant answers questions about Armature from the user guide and the developer guide (SPEC-INC-18). This page says
how well its search finds the section that answers a question, and how the numbers are made, as
[Tool selection accuracy](tool-selection.md) does for its tools.

## The question set

[`questions.json`](../../backend/src/test/resources/help/retrieval/questions.json) holds 80 questions:

| Group | Questions | What they are |
| --- | --- | --- |
| plain | 50 | Worded like the guide: "How do I share a board with someone?" (5 of them about the developer guide) |
| paraphrase | 20 | Worded unlike the guide on purpose: "give my coworker access to my dashboard" |
| uncovered | 10 | Questions the guide does not answer: "What is the weather in Paris?" |

Each question names the passages that answer it: `tasks/share-a-board` (any section of the page) or
`tasks/change-a-board-layout#put-a-gadget-across-several-columns` (that section).

## How a run is scored

A question is answered when one of the three passages the search ranks first is one it names. A passage is one section
of a page, split at its `##` and `###` headings.

`HelpRetrievalTest` runs the keyword search over every question in every build. It needs no model, and fails when fewer
than 80 percent of the plain questions are answered. It writes its numbers, the misses, and the best score of each
uncovered question to `backend/target/help-retrieval/keyword.md`.

`HybridHelpRetrievalTest` (tag `help-semantic`) runs the same questions through the search by meaning alone and through
the whole search, keywords and meaning merged, with the real embedding model (`all-MiniLM-L6-v2`, run inside the JVM). It
fails when the whole search answers fewer than 90 percent of the plain questions, or no more paraphrased ones than
keywords alone. The *Help search* job of the backend workflow runs it on every change, keeping the model between runs,
and attaches `keyword.md`, `semantic.md`, and `hybrid.md`. Nobody needs to run it on their own machine; to do so:

```bash
cd backend && ./mvnw test -Dgroups=help-semantic -DexcludedGroups= -Dtest=HybridHelpRetrievalTest
```

## Results

### After the guides gained their pages on the assistant, 2026-12-30, INC-18e

INC-18e added a user guide page and a developer guide page about asking the assistant, 11 passages in all, and the
question set was run again:

| Group | Keywords | Meaning | Both, merged |
| --- | --- | --- | --- |
| plain | 47 of 50 (94%) | 46 of 50 (92%) | 47 of 50 (94%) |
| paraphrase | 11 of 20 (55%) | 15 of 20 (75%) | 14 of 20 (70%) |

| | Strong and right | Strong and wrong | Strong, guide does not answer |
| --- | --- | --- | --- |
| Keywords alone | 45 | 12 | 0 |
| Keywords and meaning | 45 | 8 | 0 |

Keywords alone lost one paraphrase, "the assistant ignores what I ask", which now finds the start of *Ask the assistant*
before its *If it does not answer* section. The merged search, the one the app uses, is unchanged.

### Hybrid search, 2026-12-30, INC-18b

| Group | Keywords | Meaning | Both, merged |
| --- | --- | --- | --- |
| plain | 47 of 50 (94%) | 46 of 50 (92%) | 47 of 50 (94%) |
| paraphrase | 12 of 20 (60%) | 15 of 20 (75%) | 14 of 20 (70%) |

Meaning finds what words miss ("make my chart look smoother", "connect my company's API", "get rid of a widget") and
words find what meaning blurs: the problem code `ARM-SHARE-409-ALREADY-SHARED`, which meaning alone misses. Merged, the
search keeps every plain answer and gains two paraphrases. Meaning alone answers one more paraphrase than the merge, and
the merge was kept anyway: it is the only one of the three that answers both exact names and most paraphrases.

Questions still missed by both: "What is a pinned answer?" and "Why was my request refused as not permitted?" (the
problem pages that use those words outrank the pages that explain them), "install a plugin", "who is allowed to change
things", and "I'm not allowed to do this".

### Strong matches, 2026-12-30, INC-18c

A passage is strong when the search is confident enough to put it in the assistant's prompt before the model is asked
(SPEC-INC-18, decision 9). Counting each question's first passage:

| | Strong and right | Strong and wrong | Strong, guide does not answer |
| --- | --- | --- | --- |
| Keywords alone | 46 | 11 | 0 |
| Keywords and meaning | 45 | 8 | 0 |

Both evaluations fail if a question the guide does not answer gets a strong passage. A strong but wrong first passage is
mostly a near section, such as a problem page on the same subject; the assistant is told to say when the help it was
given does not answer the question.

Uncovered questions: meaning finds nothing above its floor (a cosine similarity of 0.25) for five of the ten, and the
other five score 0.30 to 0.45, where answered questions start at 0.34. As with keywords, one score cannot tell them apart;
18c sets the rule for a strong match from both.

### Keyword search (BM25), 2026-12-30, INC-18a

| Group | Answered in the top 3 |
| --- | --- |
| plain | 47 of 50 (94%) |
| paraphrase | 12 of 20 (60%) |

The three plain misses: "What is a capability?" and "What is a pinned answer?" find the problem pages that use those
words most, and "How do I write a capability?" finds the user guide's pages about capabilities before the developer
guide's, which count half. Most paraphrase misses share no word with the page that answers them ("make my chart look
smoother", "install a plugin"): that is the gap the search by meaning in 18b is for.

Of the ten uncovered questions, three find nothing and seven find a passage with a low score (2.1 to 5.0, where answered
questions score 5.6 and up), on words such as *write*, *app*, or *work*. A score alone does not tell them apart, so the
rule for when help is put in the assistant's prompt is set in 18c, with both searches.
