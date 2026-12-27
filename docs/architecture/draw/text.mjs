// Measuring and wrapping text without a browser. The widths are Helvetica's (Arial has the same), so a drawing is the
// same on every machine, which lets draw.mjs --check compare files byte for byte.
const WIDTHS = [278, 278, 355, 556, 556, 889, 667, 191, 333, 333, 389, 584, 278, 333, 278, 278, 556, 556, 556, 556, 556,
  556, 556, 556, 556, 556, 278, 278, 584, 584, 584, 556, 1015, 667, 667, 722, 722, 667, 611, 778, 722, 278, 500, 667,
  556, 833, 722, 778, 667, 778, 722, 667, 611, 722, 667, 944, 667, 667, 611, 278, 278, 278, 469, 556, 333, 556, 556,
  500, 556, 556, 278, 556, 556, 222, 222, 500, 222, 833, 556, 556, 556, 556, 333, 500, 278, 556, 500, 722, 500, 500,
  500, 334, 260, 334, 584];

export const SANS = "Helvetica, Arial, 'Segoe UI', sans-serif";
export const MONO = "ui-monospace, Menlo, Consolas, 'DejaVu Sans Mono', monospace";

export function widthOf(text, size, { bold = false, mono = false } = {}) {
  if (mono) return text.length * size * 0.61;
  let sum = 0;
  for (const char of text) sum += WIDTHS[char.charCodeAt(0) - 32] ?? 600;
  return (sum / 1000) * size * (bold ? 1.08 : 1.02);
}

/** Splits a word too long for a line where a reader would: after punctuation, or before a capital letter. */
function pieces(word, max, size, style) {
  if (widthOf(word, size, style) <= max) return [word];
  const parts = word.split(/(?<=[/.,:=&?_-])|(?<=[a-z0-9])(?=[A-Z])/);
  const lines = [];
  for (const part of parts) {
    const last = lines.at(-1);
    if (last !== undefined && widthOf(last + part, size, style) <= max) lines[lines.length - 1] = last + part;
    else lines.push(part);
  }
  return lines;
}

/** Wraps at spaces, keeping the line breaks the source wrote as \n. */
export function wrap(text, max, size, style) {
  const lines = [];
  for (const paragraph of text.split('\\n')) {
    let line = '';
    for (const word of paragraph.split(' ').filter(Boolean)) {
      const [first, ...rest] = pieces(word, max, size, style);
      if (line && widthOf(`${line} ${first}`, size, style) <= max) line += ` ${first}`;
      else {
        if (line) lines.push(line);
        line = first;
      }
      for (const piece of rest) {
        lines.push(line);
        line = piece;
      }
    }
    if (line) lines.push(line);
  }
  return lines;
}

export const escape = (text) => text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
export const round = (number) => String(Math.round(number * 10) / 10);
