import type { ThemeDefinition } from "./theme.js";

/** Contrast that text needs on its background (WCAG 2.2, 1.4.3). */
export const TEXT_CONTRAST = 4.5;

/**
 * How far apart neighboring chart colors must be for people who see colors differently: the OKLab distance, times
 * 100, under simulated protan, deutan, and tritan vision (the measure INC-16b chose the first five colors by).
 */
export const NEIGHBOR_DIFFERENCE = 8;

type Rgb = readonly [number, number, number];

/** `#rrggbb`, or `rgba(r, g, b, a)` laid over `under`; anything else cannot be checked. */
function rgbOf(color: string, under?: Rgb): Rgb {
  const hex = /^#([0-9a-f]{6})$/i.exec(color.trim());
  if (hex) {
    const value = Number.parseInt(hex[1]!, 16);
    return [(value >> 16) & 255, (value >> 8) & 255, value & 255];
  }
  const rgba = /^rgba\((\d+),\s*(\d+),\s*(\d+),\s*([\d.]+)\)$/i.exec(color.trim());
  if (rgba && under) {
    const alpha = Number(rgba[4]);
    const [r, g, b] = [rgba[1], rgba[2], rgba[3]].map(Number) as [number, number, number];
    return [r, g, b].map((channel, index) => Math.round(alpha * channel + (1 - alpha) * under[index]!)) as unknown as Rgb;
  }
  throw new Error(`Cannot read the color "${color}".`);
}

function linear(channel: number): number {
  const value = channel / 255;
  return value <= 0.04045 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4;
}

function luminance(color: Rgb): number {
  const [r, g, b] = color.map(linear) as [number, number, number];
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

/** The WCAG contrast ratio of two colors; `rgba` colors are laid over `under`. */
export function contrastRatio(a: string, b: string, under = "#ffffff"): number {
  const base = rgbOf(under);
  const [darker, lighter] = [luminance(rgbOf(a, base)), luminance(rgbOf(b, base))].sort((x, y) => x - y) as [number, number];
  return (lighter + 0.05) / (darker + 0.05);
}

/** Simulations in linear RGB: Viénot, Brettel, and Mollon (1999) for protan and deutan, Machado (2009) for tritan. */
const VISION: Readonly<Record<string, readonly (readonly number[])[]>> = {
  protan: [
    [0.11238, 0.88762, 0],
    [0.11238, 0.88762, 0],
    [0.00401, -0.00401, 1],
  ],
  deutan: [
    [0.29275, 0.70725, 0],
    [0.29275, 0.70725, 0],
    [-0.02234, 0.02234, 1],
  ],
  tritan: [
    [1.255528, -0.076749, -0.178779],
    [-0.078411, 0.930809, 0.1476],
    [0.004733, 0.691367, 0.3039],
  ],
};

function oklab(color: Rgb, vision?: readonly (readonly number[])[]): Rgb {
  let rgb = color.map(linear);
  if (vision) rgb = vision.map((row) => row.reduce((sum, weight, index) => sum + weight * rgb[index]!, 0));
  const [r, g, b] = rgb.map((value) => Math.min(Math.max(value, 0), 1)) as [number, number, number];
  const l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b);
  const m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b);
  const s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b);
  return [
    0.2104542553 * l + 0.793617785 * m - 0.0040720468 * s,
    1.9779984951 * l - 2.428592205 * m + 0.4505937099 * s,
    0.0259040371 * l + 0.7827717662 * m - 0.808675766 * s,
  ];
}

/** The smallest OKLab distance, times 100, between two colors as people with each kind of color vision see them. */
export function colorDifference(a: string, b: string): number {
  return Math.min(
    ...[undefined, ...Object.values(VISION)].map((vision) => {
      const [x, y] = [oklab(rgbOf(a), vision), oklab(rgbOf(b), vision)];
      return 100 * Math.hypot(x[0] - y[0], x[1] - y[1], x[2] - y[2]);
    }),
  );
}

/** What makes a theme hard to read, one line each; empty when it is readable. */
export function readabilityProblems(theme: ThemeDefinition): string[] {
  const t = theme.tokens;
  const problems: string[] = [];
  const needs = (what: string, foreground: string, background: string, under = t.surface): void => {
    const ratio = contrastRatio(foreground, background, under);
    if (ratio < TEXT_CONTRAST) problems.push(`${what}: ${ratio.toFixed(2)} to 1, below ${TEXT_CONTRAST}`);
  };
  for (const ground of ["background", "surface"] as const) {
    needs(`text on ${ground}`, t.text, t[ground]);
    needs(`secondary text on ${ground}`, t["text-secondary"], t[ground]);
  }
  needs("top bar text", t["bar-text"], t.bar);
  needs("quiet top bar text", t["bar-text-quiet"], t.bar);
  needs("text on a brand button", t["brand-contrast"], t.brand);
  needs("brand text on a brand tint", t["brand-ink"], t["brand-tint"]);
  const subjects = [t["subject-1"], t["subject-2"], t["subject-3"], t["subject-4"], t["subject-5"]];
  subjects.slice(1).forEach((color, index) => {
    const difference = colorDifference(subjects[index]!, color);
    if (difference < NEIGHBOR_DIFFERENCE) {
      problems.push(`chart colors ${index + 1} and ${index + 2}: ${difference.toFixed(1)} apart, below ${NEIGHBOR_DIFFERENCE}`);
    }
  });
  return problems;
}
