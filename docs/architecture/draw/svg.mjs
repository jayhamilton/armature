// The look every diagram shares: colors, icons, cards, lines, and the page they sit on. Change it here, then run
// docs/architecture/render.sh, and all of them change together.
import { SANS, MONO, escape, round, widthOf, wrap } from './text.mjs';

export const INK = '#1B2140';
export const SOFT = '#59617D';
export const LINE = '#6B7596';
export const PAGE = '#F7F8FC';

/** By what a box stands for: the web hosts' indigo for Armature, other hues for what surrounds it. */
export const LOOKS = {
  person: { fill: '#303F9F', edge: '#303F9F', ink: '#FFFFFF', soft: '#D5DAF5', tile: '#4C5BC0', icon: '#FFFFFF' },
  actor: { fill: '#303F9F', edge: '#303F9F', ink: '#FFFFFF', soft: '#D5DAF5', tile: '#4C5BC0', icon: '#FFFFFF' },
  plain: { fill: '#FFFFFF', edge: '#CDD3EC', ink: INK, soft: SOFT, tile: '#E8EAF6', icon: '#3F51B5' },
  accent: { fill: '#E8EAF6', edge: '#9FA8DA', ink: INK, soft: SOFT, tile: '#3F51B5', icon: '#FFFFFF' },
  store: { fill: '#FFFFFF', edge: '#A9D5CF', ink: INK, soft: SOFT, tile: '#DDF1EE', icon: '#00796B' },
  external: { fill: '#FFFFFF', edge: '#D3D8DE', ink: INK, soft: SOFT, tile: '#ECEFF1', icon: '#546E7A' },
  option: { fill: 'none', edge: '#8D99A6', ink: '#46505C', soft: '#66707D', tile: '#EDEFF3', icon: '#66707D', dash: '5 4' },
};

/** Line icons on a 24 by 24 grid. */
const ICONS = {
  person: '<circle cx="12" cy="8" r="4"/><path d="M4 20c1-4.2 4-6 8-6s7 1.800 8 6"/>',
  store: '<ellipse cx="12" cy="6" rx="7" ry="3"/><path d="M5 6v12c0 1.700 3.100 3 7 3s7-1.300 7-3V6M5 12c0 1.700 3.100 3 7 3s7-1.300 7-3"/>',
  screen: '<rect x="3" y="4" width="18" height="13" rx="2"/><path d="M8 21h8M12 17v4"/>',
  server: '<rect x="4" y="4" width="16" height="7" rx="2"/><rect x="4" y="13" width="16" height="7" rx="2"/><path d="M8 7.500h.01M8 16.500h.01"/>',
  spark: '<path d="M12 3l2.200 6.800L21 12l-6.800 2.200L12 21l-2.200-6.800L3 12l6.800-2.200z"/>',
  link: '<circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3c3 2.600 4 5.600 4 9s-1 6.400-4 9c-3-2.600-4-5.600-4-9s1-6.400 4-9z"/>',
  bell: '<path d="M6 16v-5a6 6 0 0 1 12 0v5l1.500 2h-15zM10 21h4"/>',
  shield: '<path d="M12 3l7 3v5c0 5-3 8.300-7 10-4-1.700-7-5-7-10V6zM9 12l2 2 4-4"/>',
  chart: '<path d="M4 4v16h16M8 16v-4M12 16V8M16 16v-6"/>',
  plug: '<path d="M9 3v5M15 3v5M6 8h12v3a6 6 0 0 1-12 0zM12 17v4"/>',
  chat: '<path d="M4 5h16v11H11l-4 4v-4H4z"/>',
  book: '<path d="M5 4h11a3 3 0 0 1 3 3v13H8a3 3 0 0 1-3-3zM5 17a3 3 0 0 1 3-3h11"/>',
  cycle: '<path d="M19 8a8 8 0 0 0-14-.500M5 3v5h5M5 16a8 8 0 0 0 14 .500M19 21v-5h-5"/>',
  box: '<path d="M12 3l8 4.500v9L12 21l-8-4.500v-9zM4 7.500l8 4.500 8-4.500M12 12v9"/>',
};

/** Which icon a box gets, from its name first and then what it is. */
const BY_NAME = [
  [/lifecycle|refresher|events?\b/i, 'cycle'], [/channel|notice|notif/i, 'bell'],
  [/repositor|postgres|indexeddb|store\b/i, 'store'], [/identity|access|guard|approved|reachable|policy/i, 'shield'],
  [/assistant|agent|ollama|anthropic|openai|copilot|codex|claude|ai (apps|models|client)|model/i, 'spark'],
  [/help/i, 'book'], [/host|portal|web app|hosts\//i, 'screen'], [/board|gadget|chart|answer/i, 'chart'],
  [/capabilit|mcp|a2a|plug|contribution/i, 'plug'], [/stream|chat/i, 'chat'],
  [/service|armature|core|elements/i, 'server'], [/client|system|subscriber|data source|endpoint/i, 'link'],
];

export function iconFor(node) {
  if (node.look === 'person') return 'person';
  if (/^people$/i.test(node.name)) return 'person';
  if (node.look === 'store' && !/ollama|anthropic/i.test(node.name)) return 'store';
  return BY_NAME.find(([pattern]) => pattern.test(node.name))?.[1] ?? 'box';
}

export const icon = (name, x, y, size, color) =>
  `<g transform="translate(${round(x)} ${round(y)}) scale(${round(size / 24 * 10) / 10})" fill="none" stroke="${color}" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">${ICONS[name]}</g>`;

export function words(text, x, y, { size = 12, color = INK, bold = false, mono = false, anchor = 'start', extra = '' } = {}) {
  return `<text x="${round(x)}" y="${round(y)}" font-size="${size}" fill="${color}"${bold ? ' font-weight="700"' : ''}${mono ? ` font-family="${MONO}"` : ''}${anchor === 'start' ? '' : ` text-anchor="${anchor}"`}${extra}>${escape(text)}</text>`;
}

export const box = (x, y, w, h, { fill = '#FFFFFF', edge = 'none', r = 12, dash, shadow = false, wide = 1.2 } = {}) =>
  `<rect x="${round(x)}" y="${round(y)}" width="${round(w)}" height="${round(h)}" rx="${r}" fill="${fill}"${edge === 'none' ? '' : ` stroke="${edge}" stroke-width="${wide}"`}${dash ? ` stroke-dasharray="${dash}"` : ''}${shadow ? ' filter="url(#lift)"' : ''}/>`;

/** A line through points, with its square turns rounded. */
export function route(points, { color = LINE, dash = false, start, end = 'arrow', wide = 1.5 } = {}) {
  let path = `M${points[0].map(round).join(' ')}`;
  for (let at = 1; at < points.length - 1; at++) {
    const [before, here, after] = [points[at - 1], points[at], points[at + 1]];
    const length = (a, b) => Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]);
    const r = Math.min(8, length(before, here) / 2, length(here, after) / 2);
    const toward = (to) => here.map((value, axis) => value + Math.sign(to[axis] - value) * r);
    path += `L${toward(before).map(round).join(' ')}Q${here.map(round).join(' ')} ${toward(after).map(round).join(' ')}`;
  }
  path += `L${points.at(-1).map(round).join(' ')}`;
  return `<path d="${path}" fill="none" stroke="${color}" stroke-width="${wide}"${dash ? ' stroke-dasharray="5 4"' : ''}/>`
    + (end ? tip(points.at(-2), points.at(-1), end, color) : '') + (start ? tip(points[1], points[0], start, color) : '');
}

function tip(from, to, shape, color) {
  const angle = (Math.atan2(to[1] - from[1], to[0] - from[0]) * 180) / Math.PI;
  const drawn = {
    arrow: `<path d="M0 0L-9 -4.500L-7 0L-9 4.500Z" fill="${color}"/>`,
    triangle: `<path d="M0 0L-13 -7L-13 7Z" fill="#FFFFFF" stroke="${color}" stroke-width="1.4"/>`,
    diamond: `<path d="M0 0L-8 -5L-16 0L-8 5Z" fill="#FFFFFF" stroke="${color}" stroke-width="1.4"/>`,
  }[shape];
  return `<g transform="translate(${to.map(round).join(' ')}) rotate(${round(angle)})">${drawn}</g>`;
}

export const badge = (text, x, y, color = '#3F51B5') =>
  `<circle cx="${round(x)}" cy="${round(y)}" r="9.5" fill="${color}" stroke="${PAGE}" stroke-width="1.5"/>${words(String(text), x, y + 3.6, { size: 10, bold: true, color: '#FFFFFF', anchor: 'middle' })}`;

/** Text on the line it belongs to, on a patch of the page's color so the line does not run through it. */
export function tag(lines, x, y, { size = 11, w, tech = [], fill = PAGE, color = '#39415F' } = {}) {
  const h = lines.length * 14 + tech.length * 12.5;
  let out = `<rect x="${round(x - w / 2)}" y="${round(y - h / 2 - 2)}" width="${round(w)}" height="${round(h + 4)}" rx="6" fill="${fill}"/>`;
  lines.forEach((line, at) => { out += words(line, x, y - h / 2 + 10.5 + at * 14, { size, color, anchor: 'middle' }); });
  tech.forEach((line, at) => { out += words(line, x, y - h / 2 + lines.length * 14 + 9.5 + at * 12.5, { size: 9.5, color: '#78809C', anchor: 'middle' }); });
  return out;
}

/** The finished file: a rounded page with the title, and the title and purpose again for a screen reader. */
export function page({ title, about, width, height, file }, inner) {
  const M = 32;
  const titles = title ? wrap(title, Math.max(width, 340), 20, { bold: true }) : [];
  const top = M + (titles.length ? titles.length * 26 + 18 : 0);
  const w = Math.max(width, ...titles.map((line) => widthOf(line, 20, { bold: true }))) + 2 * M;
  const h = top + height + M;
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${round(w)}" height="${round(h)}" viewBox="0 0 ${round(w)} ${round(h)}" role="img" font-family="${SANS}">
<!-- Drawn from ${file} by docs/architecture/draw. Do not edit: change the source and run docs/architecture/render.sh. -->
<title>${escape(title)}</title>
<desc>${escape(about)}</desc>
<defs><filter id="lift" x="-10%" y="-10%" width="120%" height="130%"><feDropShadow dx="0" dy="1.500" stdDeviation="2.500" flood-color="#303F9F" flood-opacity="0.130"/></filter></defs>
<rect width="100%" height="100%" rx="18" fill="${PAGE}"/>
${titles.map((line, at) => words(line, M, M + 16 + at * 26, { size: 20, bold: true, color: '#1A237E' })).join('\n')}
<g transform="translate(${round((w - width) / 2)} ${round(top)})">
${inner}
</g>
</svg>
`;
}
