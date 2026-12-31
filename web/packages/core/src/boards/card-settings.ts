/**
 * Settings every gadget's card has, whatever its type: today one, whether its background is transparent, and, for a bar,
 * line, or area chart, whether it says what it shows (SPEC-INC-21). The hosts'
 * `library.json` gives them to each built in type, and the backend's `mcp-app-gadget.json` to app gadgets. A gadget a
 * board kept from before they existed, or a type a capability brings without them, gets them from
 * {@link withCardSettings} when its configuration opens and when it is saved, so every gadget can have them.
 *
 * `@armature/elements`' `gadgetLook` reads the value, and the hosts' cards draw it (web/hosts/gadget-card.css).
 */

/** The key of the "Transparent background" checkbox: when true, the card has no fill and no shadow. */
export const TRANSPARENT_BACKGROUND = "transparentBackground";

/** A property as the configuration form shows it; only what this file reads is typed. */
export interface CardSettingProperty {
  key: string;
  value?: unknown;
}

/** A tab of the configuration form; only what this file reads is typed. */
export interface CardSettingPage {
  groupId?: string;
  properties?: readonly CardSettingProperty[];
}

/** The card's own part of the Configuration tab: a heading, then the checkbox, unticked. */
export function cardSettingProperties(): (CardSettingProperty & Record<string, unknown>)[] {
  return [
    { controlType: "section", key: "section-card", label: "Card", value: "", required: false, order: 90 },
    {
      controlType: "checkbox",
      key: TRANSPARENT_BACKGROUND,
      label: "Transparent background",
      value: false,
      required: false,
      order: 91,
      schema: { type: "boolean" },
    },
  ];
}

/**
 * The key of "Say what the chart shows" (SPEC-INC-21): a bar, line, or area chart writes its finding in a sentence above
 * it and points the eye at it. On unless turned off, so a chart a board kept from before it existed shows it too.
 */
export const CHART_FINDING = "chartFinding";

/** The "Say what the chart shows" checkbox, ticked, first under the chart's own heading. */
export function chartFindingProperty(): CardSettingProperty & Record<string, unknown> {
  return { controlType: "checkbox", key: CHART_FINDING, label: "Say what the chart shows", value: true, required: false, order: 10.5, schema: { type: "boolean" } };
}

const has = (pages: readonly CardSettingPage[], key: string): boolean =>
  pages.some((page) => (page.properties ?? []).some((property) => property.key === key));

/**
 * Whether these are a chart's pages that can say what it shows: a bar chart's (Round Edges) or a line or area chart's
 * (Show Timeline), under the chart's own heading. Pie, bubble, and other charts write no finding.
 */
function canSayFinding(pages: readonly CardSettingPage[]): boolean {
  return has(pages, "section-chart-props") && (has(pages, "chartRoundEdges") || has(pages, "chartTimeline"));
}

/**
 * The pages with the card's settings at the end of the Configuration tab (the first tab when none is called that),
 * or on a Configuration tab of their own when there are no tabs, and, for a bar, line, or area chart, "Say what the chart
 * shows" under the chart's heading. Pages that have them already come back unchanged, the same objects, so a gadget is not
 * saved again for nothing. The pages given are never changed.
 */
export function withCardSettings<T extends CardSettingPage>(pages: readonly T[] | undefined): T[] {
  const given = [...(pages ?? [])];
  if (canSayFinding(given) && !has(given, CHART_FINDING)) {
    const index = given.findIndex((page) => (page.properties ?? []).some((property) => property.key === "section-chart-props"));
    const target = given[index]!;
    const properties = [...(target.properties ?? [])];
    properties.splice(properties.findIndex((property) => property.key === "section-chart-props") + 1, 0, chartFindingProperty());
    given[index] = { ...target, properties };
  }
  if (has(given, TRANSPARENT_BACKGROUND)) return given;
  const added = cardSettingProperties();
  if (given.length === 0) {
    return [{ displayName: "Configuration", groupId: "config", position: 10, properties: added } as unknown as T];
  }
  const index = Math.max(0, given.findIndex((page) => page.groupId === "config"));
  const target = given[index]!;
  given[index] = { ...target, properties: [...(target.properties ?? []), ...added] };
  return given;
}

/** Whether a set of form values, or of values the assistant wrote, sets one of the card's settings. */
export function setsCardSettings(values: Readonly<Record<string, unknown>>): boolean {
  return [TRANSPARENT_BACKGROUND, CHART_FINDING].some((key) => Object.prototype.hasOwnProperty.call(values, key));
}
