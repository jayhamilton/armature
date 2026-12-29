/**
 * Links in a gadget's help page, as the help panel shows it (review entry 4).
 *
 * A gadget's page is written for the guides site (`docs/help/gadgets`), where a link such as
 * `../tasks/connect-a-gadget-to-data.md` works. The hosts copy the page into their own assets and draw it in a side
 * panel, where the same link pointed at a page the app does not have, and any link replaced the app in its own tab.
 * This points a relative page link at the guides site, and opens every link to another page in a new tab.
 *
 * @param html the help page, already rendered (and, in a host that needs it, sanitized)
 * @param helpUrl the guides site, ending in `/`, as the hosts' `environment.helpUrl`
 * @param pagePath where the page lives on that site, ending in `/`; gadget pages are under `gadgets/`
 */
export function helpPanelLinks(html: string, helpUrl: string, pagePath = "gadgets/"): string {
  return html.replace(/<a\s+href="([^"]*)"/g, (whole, href: string) => {
    const target = helpPanelHref(href, new URL(pagePath, helpUrl));
    return target === undefined ? whole : `<a target="_blank" rel="noopener noreferrer" href="${target}"`;
  });
}

/** Where one link should go, or `undefined` to leave it as it is (a link within the page, or `mailto:`). */
function helpPanelHref(href: string, page: URL): string | undefined {
  if (/^https?:\/\//i.test(href)) return href;
  if (href === "" || href.startsWith("#") || /^[a-z][a-z0-9+.-]*:/i.test(href) || href.startsWith("/")) return undefined;
  const resolved = new URL(href, page);
  resolved.pathname = resolved.pathname.replace(/\.md$/, "");
  return resolved.href.replace(/&/g, "&amp;").replace(/"/g, "&quot;");
}

/**
 * Where a help topic's page lives on the guides site, for {@link helpPanelLinks}: a Settings tab's page
 * (`settings/endpoints`) under `settings/`, a gadget's page (`table`) under `gadgets/`.
 */
export function helpPagePath(helpTopic: string): string {
  const slash = helpTopic.lastIndexOf("/");
  return slash < 0 ? "gadgets/" : `${helpTopic.slice(0, slash + 1)}`;
}

/** What the help panel needs to show one topic: its title and where its page is. */
export interface HelpTopic {
  title: string;
  helpTopic: string;
}

/**
 * The help on one tab of the Settings dialog, by the tab's label (`Endpoints`): the page `docs/help/settings/endpoints.md`,
 * which each host copies to `assets/help/settings/endpoints.md`. Both hosts name their tabs the same, so both open the same
 * page for the same tab.
 */
export function settingsTabHelp(tabLabel: string): HelpTopic {
  return { title: `${tabLabel} tab`, helpTopic: `settings/${tabLabel.trim().toLowerCase().replace(/\s+/g, "-")}` };
}
