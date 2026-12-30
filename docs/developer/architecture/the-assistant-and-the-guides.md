---
title: The assistant and the guides
description: How the assistant finds the sections of the user guide and developer guide that answer a question, grounds its reply in them, and shows where the reply came from.
topic: concept
---

# The assistant and the guides

The assistant answers questions about Armature from the two guides on this site, and from nothing else it might
remember. This page says how it finds the right section, what it is given, and what you can do so that a page you write
is found. The decision is [ADR-0041](https://github.com/jayhamilton/armature/blob/main/docs/adr/0041-the-assistant-answers-from-the-help-catalog.md);
the plan and its measured choices are in
[SPEC-INC-18](https://github.com/jayhamilton/armature/blob/main/.work/specs/SPEC-INC-18.md).

## Passages

The `help` module reads both guides from the backend's classpath: the user guide (`docs/help`) and this guide
(`docs/developer`, under the section `developer`). Each page is split into **passages** at its `##` and `###` headings.
A passage keeps its page's title, the headings above it, the page's description, and its text without MDX markup. Its
anchor is made the way Docusaurus makes heading ids, so a link to a passage opens at its heading on the site.

## Two searches, merged

`HelpSearch` asks a `HelpRetriever` for the passages that best answer a question. The one the app uses runs two
searches and merges them:

| Search | What it does | Needs |
| --- | --- | --- |
| Keywords | BM25 over the passage's title, headings, description, and text, weighted in that order. Words are stemmed, and a word in `docs/help/synonyms.json` also finds the others in its group. A problem type URI, a code name, or "the Settings tab" finds its page outright. | Nothing |
| Meaning | Each passage is turned into a vector by a small embedding model, `all-MiniLM-L6-v2`, run inside the JVM with ONNX Runtime. The question is too, and the closest passages win. | The model files, about 90 MB, downloaded once |

The two lists are merged by reciprocal rank fusion. The keyword search is always there; the search by meaning starts in
the background when the app is ready, and until its vectors are made, or if it cannot start, the keyword search answers
alone. The `helpSearch` entry of `/actuator/health` says which is answering.

A passage is a **strong match** when one search is sure of it: an exact name, or a passage both searches rank near the
top that either search scores well. Only strong matches are put in front of the model unasked.

### Settings

| Property | Default | What it does |
| --- | --- | --- |
| `armature.help.embedding.provider` (`ARMATURE_HELP_EMBEDDING`) | `onnx` | `onnx` runs the model in the JVM; `ollama` asks Ollama's `nomic-embed-text`; `none` keeps keywords only |
| `armature.help.embedding.model`, `.tokenizer` | the files at Spring AI's v2.0.0 tag | Where the model files come from; each is checked against its pinned SHA-256 before it is used |
| `armature.help.embedding.cache` (`ARMATURE_HELP_CACHE`) | a folder under the temp directory | Where the model files and the passages' vectors are kept, so a restart does not make them again |

A host with no internet access can copy the two files into the cache folder, or point the properties at its own copy.

## What the model is given

When a message reads as a question about Armature, the assistant runs the search before it calls the model. Up to two
strong matches go into the prompt as a *Help that may answer this* section, each with its link. A problem's type URI
brings its whole page. A question about the person's own things, such as *which of my boards are published*, or about
what this Armature has installed, such as *what capabilities are configured*, gets no help section, because its answer is
in their data or in the capabilities, which `navigate_boards` reads (ADR-0042).

The model can also call `search_help` itself; it gets the best passages, not whole pages. The prompt asks it to answer
from those sections, link them, and say when the guides do not cover a question.

## What the person sees

After the reply, the backend sends a `help-sources` part: the sections the reply **cited**, the sections the assistant
**read** but did not cite, and any link in the reply that points at no section. The whole reply is stored without those
links. The hosts show a **Sources** card (or *Help read* when nothing was cited), open a user guide section in the Help
panel at its heading, and open a developer guide section on this site.

With no chat model, a question about Armature is answered with the best strong match and its link, under *The assistant
is not available right now. This is what the guide says*.

## Write pages the assistant finds

- **Give every page a `description`.** It is weighed with the headings, and it is what the model reads first.
- **Use headings that name the task or thing,** such as `## Share a board with a team`. A passage is one section, and
  its headings carry most of the weight.
- **Keep sections short.** A long section is cut before it is embedded, so what comes last is found less.
- **Use the words people type.** When they type a word the guide does not use, add it to the guide's word in
  `docs/help/synonyms.json` rather than writing both everywhere.
- **Add a question to the check.** `backend/src/test/resources/help/retrieval/questions.json` lists questions and the
  passages that answer them. `HelpRetrievalTest` fails when the keyword search answers too few; see
  [Help retrieval accuracy](https://github.com/jayhamilton/armature/blob/main/docs/agent/help-retrieval.md) for the
  numbers and the hybrid check.

A change to either guide is picked up at the next build: the backend copies both guides onto its classpath, and the
vectors of changed passages are made again at start.
