import { bool, text, type GadgetConfig } from "./values.js";

/** How many subject colors a host's look has: `--app-subject-1` to `--app-subject-5`. */
export const SUBJECTS = 5;

/**
 * The colors a person can choose for a Statistic; `brand`, the default, leaves it to the title. Success, Warning, Danger,
 * and Info are status colors, the same in every theme (SPEC-INC-17); purple and teal follow the theme's colors.
 */
const THEMES: Readonly<Record<string, string>> = {
  success: "var(--app-status-good)",
  warning: "var(--app-status-warning)",
  danger: "var(--app-status-bad)",
  info: "var(--app-status-info)",
  purple: "var(--app-subject-3)",
  teal: "var(--app-subject-4)",
  neutral: "var(--app-text-secondary)",
};

/** Heights of a gadget's body in pixels; the others are {@link HEIGHT}. */
const HEIGHTS: Readonly<Record<string, number>> = { StatisticComponent: 120, VideoComponent: 380, IllustrationComponent: 380 };
const HEIGHT = 280;

/** What a host's card needs to know of the gadget in it. */
export interface GadgetLook {
  /** The gadget's color, for the card's `--app-subject`. */
  readonly subject: string;
  /** Whether the whole card has a tint of it, as single figures and notes do unless their card is transparent. */
  readonly tinted: boolean;
  /** The height of the body in pixels. */
  readonly height: number;
  /**
   * Whether the card has no fill and no shadow, so the gadget sits on the page: its "Transparent background" setting
   * (`transparentBackground`, which `@armature/core`'s `withCardSettings` gives every gadget). A transparent card has
   * no tint either.
   */
  readonly transparent: boolean;
}

/**
 * How a gadget's card looks (INC-16b), the same in every host. A subject keeps its color wherever it is: the color comes
 * from the gadget's title, not from its place on the board, so moving or removing gadgets repaints none of them.
 */
export function gadgetLook(componentType: string, config: GadgetConfig): GadgetLook {
  const isText = componentType === "TextComponent";
  const isStatistic = componentType === "StatisticComponent";
  const chosen = isStatistic ? THEMES[text(config, "statTheme")] : undefined;
  const transparent = bool(config, "transparentBackground");
  return {
    subject: isText ? "var(--app-subject-5)" : (chosen ?? `var(--app-subject-${subjectOf(text(config, "title"))})`),
    tinted: (isText || isStatistic) && !transparent,
    height: HEIGHTS[componentType] ?? HEIGHT,
    transparent,
  };
}

function subjectOf(title: string): number {
  let hash = 0;
  for (const character of title.trim().toLowerCase()) hash = (hash * 31 + character.codePointAt(0)!) >>> 0;
  return (hash % SUBJECTS) + 1;
}
