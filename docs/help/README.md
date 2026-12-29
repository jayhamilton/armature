# Help catalog

One help catalog feeds the in app help panel, the public user guide, and the assistant, so people and agents get the same answer.
It is written as **topics** (SPEC-DOCS-01), in the manner of MadCap Flare: each page is one self-contained concept,
task, or reference topic that makes sense on its own, because a reader (or the assistant) usually arrives at one
page from a search or a link, not from the page before it.

| Section | Holds | Read by |
| --- | --- | --- |
| [`problems/`](problems/) | One page per RFC 9457 problem type the API can return ([ADR-0019](../adr/0019-rfc9457-problem-details.md)) | The backend at `/help/problems/<slug>` (each problem's `_links.help`); the user guide site ([`docs/site`](../site), INC-01d5) |
| [`gadgets/`](gadgets/) | One page per built in gadget | Each host's help panel (copied into the host's assets by `npm run help:copy`, which runs on install and build); the backend at `/help/gadgets/<slug>` |
| [`settings/`](settings/) | One page per tab of the Settings dialog, short enough to read beside the tab | Each host's Settings dialog, in its help side panel (copied by `npm run help:copy` with the gadget pages); the user guide; the backend at `/help/settings/<slug>` |
| [`concepts/`](concepts/) | Concept topics: what a part of Armature is and why it works as it does | The user guide; the backend at `/help/concepts/<slug>`; the assistant as `help://concepts/<slug>` |
| [`tasks/`](tasks/) | Task topics: how to do one thing, in numbered steps | The user guide; the backend at `/help/tasks/<slug>`; the assistant as `help://tasks/<slug>` |
| [`relations/`](relations/) | One reference page per link relation (`arm:publish`), where the `arm` CURIE points | The user guide; the backend; the assistant |
| [`images/`](images/) | Pictures of the app, for concept and task pages | The user guide. The backend and the assistant do not serve them, so a page must make sense without its pictures |

The backend build copies this folder onto its classpath, so the API always serves the pages it was built with.

## Writing a topic

Pick the type first, and keep to one type per page. The user guide's table of contents is
[`docs/site/sidebars.js`](../site/sidebars.js); add every new concept or task there, beside the topics on the same
subject.

| Type | Answers | Shape |
| --- | --- | --- |
| Concept | What is it, and why? | A short explanation, a table where a table is clearer, then **Related topics** |
| Task | How do I do it? | One sentence on why, any **Before you start**, numbered **Steps** (one action each, with the on screen label in bold), the **Result**, **If it is refused** or **If it does not work** when there is something to say, then **Related topics** |
| Reference | What exactly is it? | Problems, gadgets, link relations: the fixed shapes below |

Every concept and task page starts with front matter the backend and the site both read (one `key: value` per line):

```markdown
---
title: Create a board
description: Make a new board with a title, icon, and description, or change and delete one.
topic: task
---
```

`topic` (`concept`, `task`, or `reference`) becomes the page's JSON-LD type (`HowTo` for a task, `TechArticle`
otherwise). Pages stay plain CommonMark, with no MDX, because the backend and the assistant read them as written:
link to other topics with relative paths (`../problems/board-read-only.md`), and repeat a sentence rather than
include it. Write for the person in front of the screen: name what they see, in bold, exactly as the app labels it,
and say when something has no screen yet. Use the problem's own title as the text of a link to it.

### Pictures

Show the screen a step is about, under that step, with a description that says what it shows:
`[![The gadget library open beside a board](../images/gadget-library.png)](../images/gadget-library.png)`. The link
opens it at full size. The pictures are taken from the running
app by one command ([`web/conformance/guide`](../../web/conformance/guide)); take them again when a screen changes
rather than editing one by hand. Gadget, Settings tab, and problem pages have none, because the app shows gadget and
Settings tab pages in its help panels, where the pictures are not served.

## Problem pages

The file name is the problem's slug, which is also the last segment of its `type` URI
(`https://jayhamilton.github.io/armature/problems/<slug>`). Each page starts with front matter that
must match the backend's `ProblemType` entry, then four sections:

```markdown
---
type: https://jayhamilton.github.io/armature/problems/invalid-query
title: The query cannot be applied
status: 400
code: ARM-QUERY-400-INVALID
---

# The query cannot be applied

## What happened
## Why
## What you can do
## For the assistant
```

`ProblemCatalogTest` fails the backend build when a page and its `ProblemType` disagree, when a
section is missing, when either side has no counterpart, or when no test produces the problem.
Add a problem type with the `armature-add-problem-type` skill, which writes all of these together.

Write for the person who just hit the error: what happened in plain words, why it happens, the
steps that fix it, and (for the assistant) how to answer without guessing.
