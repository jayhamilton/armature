/**
 * The guide's sections an assistant reply drew on (SPEC-INC-18, 18d), as the server's `help-sources` part sends them,
 * and how a reply's links to them behave in the panel. Both hosts use this, so a reply reads the same in each.
 */
import type { AgentUiPart } from "../agent/ag-ui.js";
import { parsePayload } from "../agent/ag-ui.js";

/** The component type of the Sources card. */
export const HELP_SOURCES = "help-sources";

/** One section of the guides. */
export interface HelpSource {
  title: string;
  /** Its place in its page, such as `Share a board > Steps`. */
  heading: string;
  /** Where this deployment serves it: `/help/tasks/share-a-board#steps`. */
  href: string;
  guide: "user" | "developer";
  /** The help panel's topic, `tasks/share-a-board`, and the section's anchor, `steps` (empty for a page's opening). */
  topic: string;
  anchor: string;
  /** Where the guides site publishes it, relative to the site; absent for a page only this deployment serves. */
  site?: string;
}

/** What the Sources card shows. */
export interface HelpSources {
  /** Sections the reply links to. */
  cited: HelpSource[];
  /** Sections the assistant was given but did not link. */
  read: HelpSource[];
  /** Links in the reply to sections the guides do not have: shown as plain words. */
  invalidLinks: string[];
}

/** The Sources card's content, or undefined for any other part. */
export function helpSourcesOf(part: AgentUiPart): HelpSources | undefined {
  if (part.type !== "component" || part.componentType !== HELP_SOURCES) return undefined;
  const payload = parsePayload(part) as Partial<HelpSources> | undefined;
  if (!payload) return undefined;
  return {
    cited: Array.isArray(payload.cited) ? payload.cited : [],
    read: Array.isArray(payload.read) ? payload.read : [],
    invalidLinks: Array.isArray(payload.invalidLinks) ? payload.invalidLinks : [],
  };
}

/** Where a help link points in the panel: `/help/tasks/share-a-board#steps` is topic `tasks/share-a-board`, anchor `steps`. */
export function helpLinkTarget(href: string): { topic: string; anchor: string } | undefined {
  const match = /^\/help\/([a-z0-9]+(?:-[a-z0-9]+)*)\/([a-z0-9]+(?:-[a-z0-9]+)*)(?:#([a-z0-9_-]+))?$/.exec(href);
  return match ? { topic: `${match[1]}/${match[2]}`, anchor: match[3] ?? "" } : undefined;
}

/** How a reply's link to a user guide section starts, once {@link assistantReplyLinks} has rewritten it. */
export const HELP_PANEL = "#help:";

/** The help panel section a rewritten reply link opens, or undefined for any other link. */
export function helpPanelTarget(href: string | null | undefined): { topic: string; anchor: string } | undefined {
  if (!href?.startsWith(HELP_PANEL)) return undefined;
  const [topic, anchor = ""] = href.slice(HELP_PANEL.length).split("@");
  return helpLinkTarget(`/help/${topic}${anchor ? `#${anchor}` : ""}`);
}

const escape = (text: string) => text.replace(/&/g, "&amp;").replace(/"/g, "&quot;").replace(/</g, "&lt;");

/**
 * An assistant reply's links, once the reply's markdown is rendered (and, in a host that needs it, sanitized):
 *
 * - a link to a section the guides do not have becomes its words;
 * - a link to a developer guide section opens the guides site in a new tab, since that guide is for people building on
 *   Armature, not people using a board;
 * - any other help link points at `#help:<topic>@<anchor>`, which {@link helpPanelTarget} reads, so the host opens it in
 *   its help panel (a fragment, not a data attribute, so Angular's sanitizer keeps it);
 * - any other link opens in a new tab, never in place of the app.
 *
 * @param helpUrl the guides site, ending in `/`, as the hosts' `environment.helpUrl`
 */
export function assistantReplyLinks(html: string, sources: HelpSources | undefined, helpUrl: string): string {
  const invalid = new Set(sources?.invalidLinks ?? []);
  const known = new Map<string, HelpSource>();
  [...(sources?.cited ?? []), ...(sources?.read ?? [])].forEach((source) => known.set(source.href, source));
  return html.replace(/<a\s+href="([^"]*)"[^>]*>([\s\S]*?)<\/a>/g, (whole, rawHref: string, words: string) => {
    const href = rawHref.replace(/&amp;/g, "&");
    if (invalid.has(href)) return words;
    const target = helpLinkTarget(href);
    if (target) {
      const source = known.get(href);
      if (source?.guide === "developer" || target.topic.startsWith("developer/")) {
        const site = source?.site;
        return site
          ? `<a target="_blank" rel="noopener noreferrer" href="${escape(new URL(site, helpUrl).href)}">${words}</a>`
          : words;
      }
      return `<a href="${HELP_PANEL}${escape(target.topic)}@${escape(target.anchor)}">${words}</a>`;
    }
    if (/^https?:\/\//i.test(href)) {
      return `<a target="_blank" rel="noopener noreferrer" href="${escape(href)}">${words}</a>`;
    }
    return words;
  });
}

/**
 * The id the guides site gives a heading (as `github-slugger`, which Docusaurus uses): the heading's words in lower
 * case, punctuation removed, spaces as hyphens. The help panel finds the cited section by it.
 */
export function headingAnchor(text: string): string {
  return text.toLowerCase().replace(/[^\p{L}\p{M}\p{N}\p{Pc} -]/gu, "").replace(/ /g, "-");
}

/** The heading in a rendered help page that has this anchor, to scroll to; undefined when there is none. */
export function findHeading(root: ParentNode, anchor: string): Element | undefined {
  if (!anchor) return undefined;
  return Array.from(root.querySelectorAll("h1, h2, h3, h4")).find(
    (heading) => headingAnchor(heading.textContent ?? "") === anchor,
  );
}
