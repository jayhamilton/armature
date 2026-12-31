/**
 * The names of a theme's colors and shapes. Each is a CSS variable the hosts draw with, `--app-<name>`
 * (web/hosts/look.css). Status colors (good, warning, bad, info), errors, and the body font are not here: they keep
 * their meaning whatever the theme, so `look.css` sets them once for light and once for dark.
 */
export const THEME_TOKENS = [
  "brand",
  "brand-contrast",
  "brand-ink",
  "brand-tint",
  "brand-tint-strong",
  "bar",
  "bar-text",
  "bar-text-quiet",
  "bar-hover",
  "bar-mark",
  "logo",
  "background",
  "surface",
  "surface-quiet",
  "text",
  "text-secondary",
  "border",
  "border-strong",
  "input-border",
  "subject-1",
  "subject-2",
  "subject-3",
  "subject-4",
  "subject-5",
  "card-radius",
  "card-shadow",
  "card-shadow-hover",
  // The face of headlines: a board's title, a gadget's title, a chart's sentence (SPEC-INC-21, 21c). The app's own font in
  // every theme but Report, which uses a serif.
  "font-headline",
] as const;

export type ThemeToken = (typeof THEME_TOKENS)[number];

/** Whether a theme draws on a light page or a dark one; the hosts keep `dark-theme` on `<body>` in step with it. */
export type ThemeMode = "light" | "dark";

/** A whole look for the app (SPEC-INC-17): one mode, and a value for every token. */
export interface ThemeDefinition {
  /** Lower case words joined by hyphens, such as `armature-dark`. */
  readonly id: string;
  readonly displayName: string;
  /** One line for the Appearance panel, such as "Deep indigo with violet". */
  readonly description: string;
  readonly mode: ThemeMode;
  readonly tokens: Readonly<Record<ThemeToken, string>>;
}

/** The theme a person sees until they choose one: Report, paper and serif headlines (SPEC-INC-21, 21e). */
export const DEFAULT_THEME_ID = "report";
