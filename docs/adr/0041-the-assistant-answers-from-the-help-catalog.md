# 41. The assistant answers from the help catalog, found by hybrid search

## Status

Accepted. The owner asked for answers grounded in the documentation on 2026-12-29, asked whether a search by meaning
would do better, chose the hybrid plan, and said to build it ([SPEC-INC-18](../../.work/specs/SPEC-INC-18.md)).

## Context and Problem Statement

The assistant could already call `search_help`, which matched words against whole pages of the user guide. It missed
questions worded unlike the guide, never saw the developer guide, returned whole pages, and was used only when the model
chose to call it. The model then answered from whatever it remembered, with no way for a person to check. How should the
assistant find and use the guides, so that its answers about Armature come from them and say where they came from?

## Considered Options

- **Keywords over sections of both guides,** put in front of the model before it answers
- **Hybrid: keywords and meaning, merged,** with a small embedding model run inside the backend
- **Meaning only,** with the embedding model
- **pgvector,** vectors kept in PostgreSQL with the rest of the data
- **Spring AI's Transformers embedding model** in place of running ONNX Runtime directly
- **Leave it to the model's tool call,** as before

## Decision Outcome

**Hybrid search over sections of both guides, used before the model answers.**

- **Sections, not pages:** each guide page is split at its `##` and `###` headings, with anchors the site also uses, so
  an answer can link the very section.
- **Two searches merged by reciprocal rank fusion:** BM25 keywords, always on, and `all-MiniLM-L6-v2` run with ONNX
  Runtime inside the JVM. Measured over 80 questions, the merge answered 94 percent of plainly worded questions and
  70 percent of paraphrased ones, against 94 and 60 for keywords alone.
- **Strong matches only, unasked:** a section goes into the prompt before the model is called only when one search is
  sure of it; none of the ten questions the guides do not cover got one.
- **Sources shown:** the backend sends a `help-sources` part listing the sections cited and read, and removes links to
  sections that do not exist; the hosts open user guide sections in the Help panel.
- **Works with no model:** a question about Armature gets the best section when no chat model answers.
- **ONNX Runtime and DJL's tokenizer, not Spring AI Transformers:** the latter downloads a PyTorch build at start from a
  host outside the pinned model files. The model and tokenizer are downloaded from pinned URLs and checked against
  pinned SHA-256 sums; `armature.help.embedding.provider=none` turns the search by meaning off.
- **In memory, not pgvector:** about a thousand sections fit in a few megabytes, and the vectors are kept on disk
  between starts. pgvector can come when there is much more to search.

## Consequences

- The backend has two new dependencies (ONNX Runtime and DJL's Hugging Face tokenizers) and downloads about 90 MB once.
- Until the vectors are made at start, or when the model cannot be had, the keyword search answers alone; the health
  endpoint says which is answering.
- Every build checks the keyword search against the question set; a workflow job checks the hybrid search with the real
  model.
- A page that is hard to find is fixed in the guide: a clearer heading, a description, a synonym, and a question added
  to the set.
