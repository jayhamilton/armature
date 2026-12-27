# The guides site

One [Docusaurus](https://docusaurus.io/) site with two guides, written as topics (concept, task, reference) in the
manner of MadCap Flare ([ADR-0014](../adr/0014-docusaurus-user-guide.md), first built in INC-01d5, reworked in
SPEC-DOCS-01):

- the **user guide**, [`docs/help`](../help), at the site's root: how to use Armature, and the gadget, problem, and
  link relation reference. Problem `type` URIs resolve here, so every error Armature returns has a page a person or
  agent can read;
- the **developer guide**, [`docs/developer`](../developer), at `/developer`: the architecture in a few topics, how
  to extend Armature, and the REST API reference generated from
  [`contracts/openapi/armature.openapi.yaml`](../../contracts/openapi/armature.openapi.yaml).

```bash
cd docs/site
npm ci
npm run build   # writes the API reference, builds into build/, and checks every problem has its page
npm start       # a live preview at http://localhost:3000/armature/
```

| What | Where |
| --- | --- |
| Site settings: GitHub Pages address, `trailingSlash: false` so `problems/<slug>` is the exact `type` URI path, `.md` read as CommonMark and `.mdx` as MDX, the developer guide as a second docs instance | `docusaurus.config.js` |
| The user guide's table of contents, grouped by what a person is doing | `sidebars.js` |
| The developer guide's table of contents, in reading order | `sidebars-developer.js` |
| The API reference topics, generated from the OpenAPI description before every build and start (not committed) | `scripts/api-reference.mjs` |
| Snippets: MDX partials shared by developer topics (the user guide stays plain markdown for the backend and the assistant) | `docs/developer/_snippets/` |
| Titles from a page's first heading, a problem's description from its "What happened" section | `parseFrontMatter` in `docusaurus.config.js` |
| JSON-LD on every page: a problem is a `DefinedTerm` whose `@id` is its `type` URI; a task topic a `HowTo`; others a `TechArticle`, with their audience | `src/theme/DocItem/Metadata/index.jsx` |
| The check that every problem type has its page with that JSON-LD | `scripts/check-problem-pages.mjs` |
| The landing page, animated with [GSAP](https://gsap.com) ([ADR-0037](../adr/0037-gsap-animates-the-landing-page.md)): each part is the finished picture first, and `useMotion` sets the starting scene only for people who have not asked for less motion | `src/pages/index.jsx`, `src/landing/` |
| The guides' colors | `src/css/custom.css` |

The **User guide** workflow builds it on every change to `docs/help`, `docs/developer`, the OpenAPI description, or this folder. On `main` it
then publishes the site to GitHub Pages, <https://jayhamilton.github.io/armature/>, where the hosts' **Help** opens. So the guides change
without a release of the backend or of a host. They describe `main`, which may be newer than an installation.

To see your own changes from a host's **Help**, run `npm start` here and point the host at it: `VITE_HELP_URL` for React,
and `npx ng serve --configuration local-help` for Angular. The backend's sign in page has the
same link, set by `ARMATURE_HELP_URL`.
