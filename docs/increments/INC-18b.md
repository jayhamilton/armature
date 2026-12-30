# INC-18b: Search by meaning, merged with keywords

Spec: [`.work/specs/SPEC-INC-18.md`](../../.work/specs/SPEC-INC-18.md). Branch: `inc/18b-hybrid-help-search`.

## 1. Goal and vision link

**Ask instead of hunt** (SPEC-INC-18). The owner chose hybrid search: help found by meaning when an embedding model is
there, by keywords always, the two lists merged. This part builds it, with no visible change yet.

## 2. What was built

- **`SemanticRetriever`,** the second `HelpRetriever`: every passage is embedded (its heading path, the page's
  description, and the start of its text) and a question finds the passages with the highest cosine similarity, from
  0.25 up. The model is opened and the passages embedded in the background once the application is ready; until then,
  with no model, or when the model stops answering, it finds nothing and the keywords answer alone. A failed model is
  tried again five minutes later. The vectors live in memory and in a file keyed by the model's name and each passage's
  text, so a restart embeds only what changed; changed pages (a capability activated) are embedded again in the
  background.
- **The embedding model, three ways** (`armature.help.embedding.provider`, `ARMATURE_HELP_EMBEDDING`):
  - `onnx`, the default: `all-MiniLM-L6-v2` run inside the backend by `OnnxEmbeddingSource` with ONNX Runtime and DJL's
    tokenizer, mean pooled over the word pieces. Its model (90 MB) and tokenizer are downloaded once from the Spring AI
    repository's `v2.0.0` tag into the cache folder, each checked by SHA-256; a `file:` path serves networks that block
    the download. No model server, no key, no download at run time beyond those two files.
  - `ollama`: `nomic-embed-text` on the Ollama the assistant chats with.
  - `none`: keywords only.
- **`HybridHelpRetriever`** (Composite, now the `HelpRetriever` everyone gets): a page named exactly stays first, then the
  two lists are merged by reciprocal rank fusion, `1 / (60 + rank)` per list, summed.
- **`helpSearch` in `/actuator/health`:** always up; says `hybrid` or `keyword only`, the model, and why when it is not
  used.
- **Settings and docs:** `application.properties` (the model's address and checksums, the cache folder; Spring AI's own
  Ollama embedding model switched off), `MODEL_INTEGRATION.md`, a note in *Run Armature locally* that the model downloads
  once and how to skip it, two dependency policy rows.
- **The hybrid evaluation** (`HybridHelpRetrievalTest`, tag `help-semantic`) and the backend workflow's *Help search*
  job, which keeps the model between runs and attaches the numbers. The ordinary build and the Windows job leave it out.

## 3. Diagrams changed

- `docs/architecture/modules/module-help.adoc` (generated): the two new retrievers and the start up event.
- `docs/patterns/index.md` (generated): `HybridHelpRetriever` as a Composite.

## 4. Decisions

Recorded in the spec's *Decisions taken while building*, 5 to 8: ONNX Runtime directly rather than Spring AI's
Transformers module (which downloads PyTorch at run time; setting `onnx`, not `transformers`); the model's files pinned
to a tag and checked; Spring AI's own Ollama embedding model switched off; standard rank fusion, not tuned to the
questions.

## 5. Evidence

| Group | Keywords | Meaning | Both, merged |
| --- | --- | --- | --- |
| plain (50) | 94% | 92% | 94% |
| paraphrase (20) | 60% | 75% | 70% |

Measured locally with the real model; the CI job repeats it. Meaning alone misses the problem code
`ARM-SHARE-409-ALREADY-SHARED`, which the merge keeps. Indexing the 378 passages takes a few seconds. New tests:
`SemanticRetrieverTest` (with a stand in model: index, cache kept across a restart and not shared between models, a
failing or unopenable model reported and not thrown, a file with the wrong checksum never used), `HybridHelpRetrieverTest`
(fusion order, exact names first, keywords alone with no model). The backend suite passes locally (630 tests). No
ordinary test downloads or runs a model.

## 6. Not done and why

- The assistant does not use passages yet; `search_help` still answers with pages. Citable passages, help in the turn,
  the rule for a strong match, and the Sources card are 18c.
- pgvector: not needed at this size (spec, open question 2).

## 7. Next part's entry criteria

18a merged.
