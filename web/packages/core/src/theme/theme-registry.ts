import { BUILT_IN_THEMES } from "./theme-catalog.js";
import { DEFAULT_THEME_ID, THEME_TOKENS, type ThemeDefinition } from "./theme.js";

/**
 * The themes a person can choose, by id (SPEC-INC-17). Hosts ask the registry for a theme instead of branching on
 * its name, and draw it with {@link themeStyle}.
 *
 * Pattern: Strategy with registry. Each theme is a set of values the hosts draw with; this class selects one by id.
 *
 * Principle: Open/Closed. A new theme is a new entry in the catalog (or one `register` call); no host changes.
 *
 * Why here: both hosts and the backend need the same list, and a host must never be left without a theme, so an
 * unknown or missing id falls back to the default.
 *
 * How to extend: add the theme to `contracts/themes/themes.json` and `theme-catalog.ts`; `themes.test.ts` checks
 * that it is readable.
 *
 * See also: `docs/patterns/strategy-registry.md`.
 *
 * @pattern Strategy with registry
 * @role Registry
 * @principle Open/Closed: a new theme is a new entry; hosts never branch on a theme's id.
 */
export class ThemeRegistry {
  private readonly themes = new Map<string, ThemeDefinition>();

  constructor(themes: readonly ThemeDefinition[] = BUILT_IN_THEMES) {
    for (const theme of themes) this.register(theme);
  }

  /**
   * Adds a theme.
   * @throws Error if the id is taken, or a token has no value; a half theme would leave the app partly unstyled.
   */
  register(theme: ThemeDefinition): void {
    if (this.themes.has(theme.id)) throw new Error(`A theme with the id "${theme.id}" is already registered.`);
    const missing = THEME_TOKENS.filter((token) => !theme.tokens[token]);
    if (missing.length > 0) throw new Error(`The theme "${theme.id}" has no value for ${missing.join(", ")}.`);
    this.themes.set(theme.id, theme);
  }

  /** Every theme, in the order they were registered. */
  all(): readonly ThemeDefinition[] {
    return [...this.themes.values()];
  }

  has(id: string): boolean {
    return this.themes.has(id);
  }

  /** The theme with this id; the default for an absent or unknown one, so a host always has something to draw. */
  themeOf(id: string | null | undefined): ThemeDefinition {
    return (id ? this.themes.get(id) : undefined) ?? this.themes.get(DEFAULT_THEME_ID) ?? this.all()[0]!;
  }
}

/** The built in themes, shared by every host. */
export const themes = new ThemeRegistry();

/** A theme's values as the CSS variables the hosts draw with, such as `--app-bar`, to set on `<html>`. */
export function themeStyle(theme: ThemeDefinition): Readonly<Record<string, string>> {
  return Object.fromEntries(THEME_TOKENS.map((token) => [`--app-${token}`, theme.tokens[token]]));
}
