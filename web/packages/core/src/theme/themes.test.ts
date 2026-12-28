import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { describe, it } from "node:test";
import { colorDifference, contrastRatio, readabilityProblems } from "./readability.js";
import { BUILT_IN_THEMES } from "./theme-catalog.js";
import { ThemeRegistry, themes, themeStyle } from "./theme-registry.js";
import { DEFAULT_THEME_ID, THEME_TOKENS, type ThemeDefinition } from "./theme.js";

/** The repository's root, from `dist/theme/` once built. */
const root = new URL("../../../../../", import.meta.url);

describe("the built in themes", () => {
  it("are the ones in contracts/themes/themes.json, which the backend reads too", () => {
    const contract = JSON.parse(readFileSync(new URL("contracts/themes/themes.json", root), "utf8")) as { themes: unknown };
    assert.deepEqual(BUILT_IN_THEMES, contract.themes);
  });

  it("are all readable: text contrast and chart colors people with any color vision can tell apart", () => {
    for (const theme of BUILT_IN_THEMES) assert.deepEqual(readabilityProblems(theme), [], theme.id);
  });

  it("start with Armature dark, the default, and give every token a value", () => {
    assert.equal(BUILT_IN_THEMES[0]?.id, DEFAULT_THEME_ID);
    for (const theme of BUILT_IN_THEMES) assert.deepEqual(Object.keys(theme.tokens).sort(), [...THEME_TOKENS].sort(), theme.id);
  });

  it("include today's two looks exactly as web/hosts/look.css draws them", () => {
    const css = readFileSync(new URL("web/hosts/look.css", root), "utf8");
    const normal = (value: string): string => value.toLowerCase().replace(/^#([0-9a-f])([0-9a-f])([0-9a-f])$/, "#$1$1$2$2$3$3");
    const block = (selector: string): Record<string, string> => {
      const start = css.indexOf(`${selector} {`);
      const body = css.slice(start, css.indexOf("\n}", start));
      return Object.fromEntries([...body.matchAll(/--app-([a-z0-9-]+):\s*([^;]+);/g)].map((match) => [match[1]!, normal(match[2]!.trim())]));
    };
    const light = block(":root");
    const dark = { ...light, ...block(".dark-theme") };
    for (const [id, look] of [["armature-light", light], ["armature-dark", dark]] as const) {
      const theme = themes.themeOf(id);
      for (const token of THEME_TOKENS) assert.equal(look[token], theme.tokens[token], `${id}: --app-${token}`);
    }
  });
});

describe("ThemeRegistry", () => {
  it("falls back to the default for an absent or unknown id", () => {
    assert.equal(themes.themeOf(undefined).id, DEFAULT_THEME_ID);
    assert.equal(themes.themeOf("no-such-theme").id, DEFAULT_THEME_ID);
    assert.equal(themes.themeOf("cosmic").id, "cosmic");
  });

  it("refuses a second theme with the same id, and a theme with a token left out", () => {
    const registry = new ThemeRegistry();
    assert.throws(() => registry.register(BUILT_IN_THEMES[0]!), /already registered/);
    const tokens: Record<string, string> = { ...BUILT_IN_THEMES[0]!.tokens };
    delete tokens["bar"];
    assert.throws(() => registry.register({ ...BUILT_IN_THEMES[0]!, id: "half", tokens } as ThemeDefinition), /no value for bar/);
  });

  it("draws a theme as the CSS variables the hosts use", () => {
    const style = themeStyle(themes.themeOf("cosmic"));
    assert.equal(style["--app-bar"], "#252547");
    assert.equal(style["--app-subject-1"], "#a16eff");
    assert.equal(Object.keys(style).length, THEME_TOKENS.length);
  });
});

describe("readability", () => {
  it("measures contrast the WCAG way", () => {
    assert.equal(contrastRatio("#000000", "#ffffff").toFixed(1), "21.0");
    assert.equal(contrastRatio("#777777", "#ffffff").toFixed(2), "4.48");
    // A tint is laid over the surface under it.
    assert.ok(contrastRatio("#155fc4", "rgba(26, 111, 224, 0.08)", "#ffffff") > 4.5);
  });

  it("finds colors that look alike to people who see colors differently", () => {
    // Red and green are far apart for most people, and close for someone with deutan vision.
    assert.ok(colorDifference("#d62728", "#2ca02c") < 8);
    assert.ok(colorDifference("#1a73e8", "#e2631a") > 8);
  });

  it("names what makes a theme hard to read", () => {
    const base = themes.themeOf("armature-light");
    const muddy: ThemeDefinition = { ...base, id: "muddy", tokens: { ...base.tokens, "text-secondary": "#b0b0b0", "subject-2": "#1b74e6" } };
    const problems = readabilityProblems(muddy);
    assert.ok(problems.some((problem) => problem.startsWith("secondary text on surface")), problems.join("; "));
    assert.ok(problems.some((problem) => problem.startsWith("chart colors 1 and 2")), problems.join("; "));
  });
});
