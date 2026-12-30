/**
 * Settings every gadget's card has, whatever its type: today one, whether its background is transparent. The hosts'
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
 * The pages with the card's settings at the end of the Configuration tab (the first tab when none is called that),
 * or on a Configuration tab of their own when there are no tabs. Pages that have them already come back unchanged,
 * the same objects, so a gadget is not saved again for nothing. The pages given are never changed.
 */
export function withCardSettings<T extends CardSettingPage>(pages: readonly T[] | undefined): T[] {
  const given = [...(pages ?? [])];
  if (given.some((page) => (page.properties ?? []).some((property) => property.key === TRANSPARENT_BACKGROUND))) return given;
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
  return Object.prototype.hasOwnProperty.call(values, TRANSPARENT_BACKGROUND);
}
