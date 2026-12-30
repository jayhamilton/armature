// @ts-check
/**
 * The Armature guides (ADR-0014, INC-01d5, SPEC-DOCS-01), as one static site with two audiences:
 *
 * - the **user guide**, `docs/help` (the help catalog the backend, the help panel, and the assistant also read),
 *   at the site's root: concept and task topics, and the gadget, problem, and link relation reference;
 * - the **developer guide**, `docs/developer`, at `/developer`: architecture, extending Armature, and the REST API
 *   reference generated from `contracts/openapi/armature.openapi.yaml`.
 *
 * Problem pages are published at exactly the paths their `type` URIs use,
 * https://jayhamilton.github.io/armature/problems/<slug>, which is why `url` and `baseUrl` are GitHub Pages' and
 * `trailingSlash` is false.
 */
const { themes } = require('prism-react-renderer');

/** @type {import('@docusaurus/types').Config} */
module.exports = {
  title: 'Armature',
  // The app's subtitle (environment.applicationSubtitle in each host); the navbar shows it beside the title too.
  tagline: 'A dynamic genai dashboard framework',
  favicon: 'img/logo.svg',
  url: 'https://jayhamilton.github.io',
  baseUrl: '/armature/',
  trailingSlash: false,
  organizationName: 'jayhamilton',
  projectName: 'armature',
  onBrokenLinks: 'throw',
  // The help pages are plain markdown (the help panel and the backend read them as such), so they are
  // parsed as CommonMark, not MDX.
  markdown: {
    format: 'detect',
    hooks: { onBrokenMarkdownLinks: 'throw' },
    // The pages keep the front matter the help panel and the backend expect; the site fills in a title
    // from the first heading (gadget pages start with "## Bar Chart") and, for a problem, a description
    // from its "What happened" section, so search results and the JSON-LD say something useful.
    parseFrontMatter: async (params) => {
      const result = await params.defaultParseFrontMatter(params);
      const heading = params.fileContent.match(/^#{1,2}\s+(.+)$/m);
      if (!result.frontMatter.title && heading) result.frontMatter.title = heading[1].trim();
      const happened = params.fileContent.match(/^## What happened\s*\n+([^#]+?)(?:\n\s*\n|$)/m);
      if (!result.frontMatter.description && happened) result.frontMatter.description = happened[1].replace(/\s+/g, ' ').trim();
      return result;
    },
  },
  i18n: { defaultLocale: 'en', locales: ['en'] },
  presets: [
    [
      'classic',
      /** @type {import('@docusaurus/preset-classic').Options} */
      ({
        docs: {
          path: '../help',
          routeBasePath: '/',
          sidebarPath: require.resolve('./sidebars.js'),
          // docs/help/README.md is for people writing help pages, not for readers of the guide.
          exclude: ['README.md'],
        },
        blog: false,
        theme: { customCss: require.resolve('./src/css/custom.css') },
      }),
    ],
  ],
  plugins: [
    [
      '@docusaurus/plugin-content-docs',
      /** @type {import('@docusaurus/plugin-content-docs').Options} */
      ({
        id: 'developer',
        path: '../developer',
        routeBasePath: 'developer',
        sidebarPath: require.resolve('./sidebars-developer.js'),
      }),
    ],
  ],
  themeConfig:
    /** @type {import('@docusaurus/preset-classic').ThemeConfig} */
    ({
      navbar: {
        title: 'Armature',
        logo: { alt: '', src: 'img/logo.svg' },
        items: [
          // Hidden on narrow screens by custom.css, like the app's top bar does.
          { type: 'html', position: 'left', className: 'navbar-subtitle', value: 'A dynamic genai dashboard framework' },
          { type: 'docSidebar', sidebarId: 'user', position: 'left', label: 'User guide' },
          { type: 'docSidebar', sidebarId: 'developer', docsPluginId: 'developer', position: 'left', label: 'Developer guide' },
          { to: '/developer/api/reference', position: 'left', label: 'API reference' },
          { href: 'https://github.com/jayhamilton/armature', label: 'GitHub', position: 'right' },
        ],
      },
      prism: { theme: themes.github, darkTheme: themes.dracula },
    }),
};
