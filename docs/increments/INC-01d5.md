# INC-01d5: The first user guide build

Spec: [`.work/specs/SPEC-INC-01d.md`](../../.work/specs/SPEC-INC-01d.md), the INC-01d5 section, with
decisions 20 and 21 taken under [ADR-0025](../adr/0025-increments-proceed-without-approval.md).
Branch: `inc/01d5-user-guide`, from `main` at `c24207e` (INC-01d4b merged, PR #21).

## 1. Goal and vision link

Build the help catalog into the public user guide, so every problem `type` URI has a page to resolve
to (ADR-0014, plan "User guide site"). Serves **No assumptions**: a person or agent who meets a
problem follows its `type` to a page that says what happened and what to do, and the page carries
structured data an agent can read.

## 2. What was built

| Piece | Contents |
| --- | --- |
| `docs/site` | Docusaurus 3.10 over `docs/help`: problems and gadgets, one sidebar category each, a landing page, GitHub Pages' address and base path |
| Routes | `trailingSlash: false`, so `problems/<slug>` builds to `problems/<slug>.html`, the exact path of `https://jayhamilton.github.io/armature/problems/<slug>` (decision 21) |
| Pages as they are | Read as CommonMark; a missing title comes from the first heading, a problem's description from its "What happened" section (decision 20). The help panel and the backend see no change |
| JSON-LD | Every page: a problem is a `DefinedTerm` (`@id` its `type` URI, `termCode` its code); any other page a `TechArticle` |
| Check | `scripts/check-problem-pages.mjs`, run by `npm run build`: every problem's `type` is `.../problems/<slug>`, its page exists, and the page's JSON-LD names that URI |
| CI | The **User guide** workflow builds the site on every change to `docs/help` or `docs/site` |

## 3. Diagrams changed

None.

## 4. Decisions

Decisions 20 (the site adapts to the help pages) and 21 (`trailingSlash: false` for exact `type`
paths), in the spec. ADR-0014 is now implemented apart from publishing.

## 5. Evidence

- `cd docs/site && npm ci && npm run build`: the site builds with `onBrokenLinks` and broken markdown
  links set to fail, and the check reports "Every problem type has its page (14)".
- In the built `problems/board-version-conflict.html`: the title "The board changed since you last
  read it", and JSON-LD `{"@type":"DefinedTerm","@id":"https://jayhamilton.github.io/armature/problems/board-version-conflict","termCode":"ARM-BOARD-412-VERSION-CONFLICT",...}`
  with the "What happened" text as its description. Gadget pages are titled from their heading
  ("Bar Chart").
- The User guide workflow: on the pull request.

## 6. Not done and why

- **Publishing to GitHub Pages:** needs the owner to turn Pages on for the repository (Settings,
  Pages, source GitHub Actions). Then a deploy job in the User guide workflow publishes `build/`, and
  every problem `type` URI resolves. Until then the URIs are identifiers only, and the backend's
  `_links.help` serves each deployment's own copy.
- **Help in the hosts' help panel, `search_help`, MCP help resources:** with the assistant's help work.
- **Versioned docs, `tasks/` and `concepts/` pages:** as Armature ships versions and pages are written.

## 7. Next increment's entry criteria

INC-01 is complete once this is merged: board resources, persistence, identity, sharing, the local
first hosts, and the user guide build. The plan's next increment is INC-02. Its first step is its
spec, read from the plan's INC-02 section.

Size: about 340 changed lines excluding the lock file (site configuration, theme, and check 150;
workflow 35; docs, spec, and this report 155), under the 1,500 guideline.
