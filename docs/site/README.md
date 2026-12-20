# User guide site

The public user guide is where problem `type` URIs resolve, so every error Armature returns has a page a person or agent can read.

It is [Docusaurus](https://docusaurus.io/) over [`docs/help`](../help) ([ADR-0014](../adr/0014-docusaurus-user-guide.md)), first built in INC-01d5.

```bash
cd docs/site
npm ci
npm run build   # builds into build/ and checks every problem has its page
npm start       # a live preview at http://localhost:3000/armature/
```

| What | Where |
| --- | --- |
| Site settings: GitHub Pages address, `trailingSlash: false` so `problems/<slug>` is the exact `type` URI path, markdown read as CommonMark | `docusaurus.config.js` |
| Titles from a page's first heading, a problem's description from its "What happened" section | `parseFrontMatter` in `docusaurus.config.js` |
| One sidebar category per folder of `docs/help` | `sidebars.js` |
| JSON-LD on every page: a problem is a `DefinedTerm` whose `@id` is its `type` URI | `src/theme/DocItem/Metadata/index.jsx` |
| The check that every problem type has its page with that JSON-LD | `scripts/check-problem-pages.mjs` |
| The landing page | `src/pages/index.md` |

The **User guide** workflow builds it on every change to `docs/help` or this folder. Publishing to
GitHub Pages is not set up yet: it needs Pages turned on for the repository (Settings, Pages, source
GitHub Actions), and then a deploy job in that workflow.
