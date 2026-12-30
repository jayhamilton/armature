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

## Results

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
