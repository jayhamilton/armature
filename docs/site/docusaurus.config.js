// @ts-check
/**
 * The Armature user guide (ADR-0014, INC-01d5): `docs/help` built as a static site. Problem pages are
 * published at exactly the paths their `type` URIs use, https://jayhamilton.github.io/armature/problems/<slug>,
 * which is why `url` and `baseUrl` are GitHub Pages' and `trailingSlash` is false.
 */
const { themes } = require('prism-react-renderer');

/** @type {import('@docusaurus/types').Config} */
module.exports = {
  title: 'Armature',
  tagline: 'A runtime for interfaces that are described rather than built',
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
        theme: {},
      }),
    ],
  ],
  themeConfig:
    /** @type {import('@docusaurus/preset-classic').ThemeConfig} */
    ({
      navbar: {
        title: 'Armature',
        items: [
          { type: 'docSidebar', sidebarId: 'help', position: 'left', label: 'Help' },
          { href: 'https://github.com/jayhamilton/armature', label: 'GitHub', position: 'right' },
        ],
      },
      prism: { theme: themes.github, darkTheme: themes.dracula },
    }),
};
