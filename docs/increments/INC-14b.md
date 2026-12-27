# INC-14b: Datasets

Spec: [`.work/specs/SPEC-INC-14.md`](../../.work/specs/SPEC-INC-14.md). Branch: `inc/14b-datasets`.

## 1. Goal and vision link

**Consolidation without a new monolith.** Jira's gadgets show a saved filter: a question someone set up once. This part
gives Armature the same for data that is not Armature's. Someone who knows a service makes *Open tickets by status* by
clicking; everyone else picks it for a gadget, or asks the assistant.

## 2. What was built

- **A Datasets tab in Settings, in both hosts.** Choose an endpoint, select **Read**, and pick from what the service
  answered: rows for a table, a name and a number for a chart, a count or a total for each value of a field, or one number.
  The preview is drawn by the gadget itself. Nobody types a JSON Pointer. It is one element, `armature-dataset-editor`,
  which both hosts show.
- **`/dataset`,** a TMF 630 resource, with `/dataset/preview` for one that is not saved yet.
- **Counting, adding up, and grouping on the server** (`summarize` in `DataShaping`), so a service that only lists its
  tickets can feed a chart. Every kind of data source can use it.
- **Gadgets name a dataset** (`DatasetSource`), so correcting one corrects every gadget that shows it. The picker lists the
  datasets a gadget can draw. Endpoints picked earlier keep working.
- **The assistant answers from datasets,** each organization's from its own.
- **A path stays under its endpoint's address,** for every source. Before, `/../admin` or `@other.example/` could leave it.
- **Tags are gone from the Endpoints tab.** They chose what a gadget offered, which shapes now do. The API keeps them.

## 3. Diagrams changed

`docs/architecture/c4/data-sources.puml`: the dataset editor, `DatasetController`, and `DatasetSource`.

## 4. Decisions

Decisions 7 to 14 in the spec. No new ADR: the strategy seam gained one default method, `resolve`.

**One differs from the spec's scope.** It said that a gadget may no longer name any path on an endpoint. Gadgets still may:
anyone who can change a board can also make a dataset for the same path, so refusing it would protect nothing. The
documentation says what follows: an endpoint's key should only read what everyone may see.

## 5. Evidence

- **With a real public API, by hand, in both hosts:** 200 to-dos from `jsonplaceholder.typicode.com` were counted by whether
  they are done, saved, and shown in a Bar Chart (110 and 90), using only the screen.
- **With a real backend, in both hosts:** `sign-in.e2e.spec.ts` has an administrator define an endpoint, and another person
  make a dataset of it and put it on a board.
- **With the local model** (`qwen3.5:4b`), once: asked how many warehouse tasks are done, it chose the dataset by itself.
- **GitHub's checks found one fault:** Angular's dev server matched `/dataset` as a prefix and passed the editor's own file,
  `/dataset-editor-….js`, to the backend. The rule now matches the path alone.
- `DatasetApiTest` (another organization neither sees nor reads one), `DataShapingTest`, `EndpointClientPathTest`,
  `dataset-form.test.ts`, `host-boards.test.ts`, and in both hosts `datasets.spec.ts` and `settings-and-forms.spec.ts`.

## 6. Not done and why

- **Counts cover what the service answers.** Of a list sent in pages, only the page that is read is counted. The screen
  says so. Following pages is not in the spec.
- **Datasets and endpoints are lost at a restart,** and endpoints are shared by every organization. Both are 14c.
- **No averages, dates by month, or filters.** The service's own query, in the path, can filter.
- **The assistant knows at most 20 datasets of an organization,** by name, because each is a line in a small model's prompt.

## 7. Next part's entry criteria

14c (ready for real use) needs the owner's go ahead.
