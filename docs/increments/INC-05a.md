# INC-05a: Data views and answers

Spec: [`.work/specs/SPEC-INC-05.md`](../../.work/specs/SPEC-INC-05.md), the INC-05a section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/05a-answers`, from `bb34334`
(INC-04 complete, PR #37).

## 1. Goal and vision link

The first step of *ask, answer, pin, return*: the assistant can answer a question about the person's
services with live data, and the answer is a resource that outlives the chat. Serves **return to
information** (an answer that can be read again, and in 05b pinned and kept current) and
**consolidation** (one question answered from whichever demo service holds the data).

## 2. What was built

| Piece | Contents |
| --- | --- |
| Data views | `DataView` (id, title, description, gadget type and values, data source with its query), `DataViewProvider`, and `DataViewCatalog` in the `datasource` module; two views with one id stop the application from starting |
| Demo views | `DemoDataViews`: `fiber-connection`, `5g-usage`, `devices`, `billing-charges`. `DemoSetup` now builds the *Customer services* board from the same four views, so the board and the assistant read the same queries |
| `answer` module | `Answer` (question, gadget, the data as read, when), `AnswerService` (reads the gadget's data source once through `GadgetDataService.value`), `AnswerRepository` with in memory and PostgreSQL adapters (`V7__answer.sql`, plain SQL through `JdbcClient`), `AnswerController` and `AnswerLinks` |
| Resource | `GET /answer` (own answers, newest first, TMF 630 query rules) and `GET /answer/{id}`; only the person who asked can read one |
| Tool | `answer_with_gadget(question, view, title?, type?)` in `AgentTools`: reads the view as the signed in person, keeps the answer, adds an `answer` part to the chat (`{ href, id }`), and gives the model the data (at most 4,000 characters) with an instruction to answer from it. The system prompt lists the views like the gadget types |

## 3. Diagrams changed

New: component view [answers](../architecture/c4/answers.svg), module `answer`. Changed: module
overview, modules `agent` and `demo`.

## 4. Decisions

Decisions 1 to 5 of the spec are carried out here; no ADR. The one to revisit first: **decision 2,
answering from named data views** rather than letting the model write queries. It suits a small local
model, and the views are where capabilities will contribute their data in INC-06.

## 5. Evidence

- `AnswerApiTest`: an answer keeps its question, gadget, and data; another person gets `404`; nobody
  signed in gets `401`; a missing question or data source is refused.
- `AnswerWithDataTest` (real port, demo services over HTTP): during an outage, *"Is my fiber up?"*
  answered from `fiber-connection` keeps `Down` and a statistic gadget bound to `demo-fiber`; a view
  can be shown in another gadget type with its own title.
- `AgentToolsTest`: not signed in, an unknown view, and an unknown gadget type each come back as text
  for the model, with no part shown.
- `AnswerRepositoryContract` passes in memory and on PostgreSQL.
- The whole backend suite passes locally; GitHub checks on the pull request.

## 6. Not done and why

- **Pinning** is 05b, the web card 05c.
- **Tool selection measurement:** the tool count goes from three to four. The measurement was not run
  (the owner asked on 2026-12-21 not to have work that needs a local model run for now);
  `docs/agent/tool-selection.md` says what to add when it is.
- **No `.http` walkthrough:** answers are made only by the assistant, so there is nothing to create
  from a walkthrough yet.

## 7. Next part's entry criteria

05b (pinned answers) starts from this merge with every check green.
