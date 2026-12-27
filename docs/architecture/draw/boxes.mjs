// Draws everything made of boxes and lines: C4 views, the overview, states, and classes.
import { layout } from './layout.mjs';
import { LOOKS, INK, SOFT, LINE, PAGE, badge, box, icon, iconFor, route, tag, words } from './svg.mjs';
import { escape, round, widthOf, wrap } from './text.mjs';

const HUES = ['#3F51B5', '#00796B', '#A14A00', '#7B3FA0', '#1976A8', '#A3324F', '#5B6B1E'];
/** More labels than this do not fit on the lines: they become numbers, with a key below. */
const LABELS_ON_LINES = 11;

export function card(node, w = 214) {
  const inner = w - 28;
  const names = wrap(node.name, inner - 38, 13.5, { bold: true });
  const techs = node.tech ? wrap(node.tech, inner - 38, 10) : [];
  const texts = node.text ? wrap(node.text, inner, 11.5) : [];
  const head = Math.max(30, names.length * 16 + techs.length * 13);
  const h = 14 + head + (texts.length ? 9 + texts.length * 15 : 0) + 13;
  const draw = (x, y, height) => {
    const look = LOOKS[node.look] ?? LOOKS.plain;
    let out = box(x, y, w, height, { fill: look.fill, edge: look.edge, dash: look.dash, shadow: !look.dash });
    out += box(x + 14, y + 14, 28, 28, { fill: look.tile, r: 8 }) + icon(iconFor(node), x + 19, y + 19, 18, look.icon);
    const top = y + 14 + (head === 30 && names.length === 1 && !techs.length ? 19 : 12);
    names.forEach((line, at) => { out += words(line, x + 52, top + at * 16, { size: 13.5, bold: true, color: look.ink }); });
    techs.forEach((line, at) => { out += words(line, x + 52, top + names.length * 16 - 2 + at * 13, { size: 10, color: look.soft }); });
    texts.forEach((line, at) => { out += words(line, x + 14, y + 14 + head + 20 + at * 15, { size: 11.5, color: look.soft }); });
    return out;
  };
  return { ...node, w, h, draw };
}

export function drawGraph({ nodes, edges, groups }) {
  const bands = bandsOf(nodes, edges, groups);
  const cards = nodes.map((node) => ({ ...card(node), band: bands.get(node.group ?? node.id) }));
  const numbered = edges.filter((edge) => edge.label).length > LABELS_ON_LINES;
  // The first row in a frame keeps clear of its name, the last one of its lower edge.
  const inside = (edge, id) => nodes.find((node) => node.id === edge.from).group === id && nodes.find((node) => node.id === edge.to).group === id;
  for (const one of cards) {
    if (!one.group) continue;
    if (!edges.some((edge) => edge.to === one.id && inside(edge, one.group))) one.head = 26;
    if (!edges.some((edge) => edge.from === one.id && inside(edge, one.group))) one.tail = 14;
  }
  const lines = edges.map((edge) => ({ ...edge, label: undefined, words: edge.label }));
  if (!numbered) for (const line of lines) if (line.words) Object.assign(line, labelled(line.words, line.tech, 172));
  const placed = layout(cards, lines);
  const hues = new Map([...new Set(edges.map((edge) => edge.from))].map((id, at) => [id, HUES[at % HUES.length]]));

  // Room for the frames around the systems.
  const side = groups.length ? 22 : 0;
  let out = '';
  for (const group of groups) {
    const members = cards.filter((one) => one.group === group.id);
    const top = Math.min(...members.map((one) => one.top)) - 34;
    const bottom = Math.max(...members.map((one) => one.top + one.h)) + 18;
    out += box(0, top, placed.width + 2 * side, bottom - top, { fill: '#EEF0FA', edge: '#C5CAE9', r: 16 });
    out += words(group.name, 16, top + 20, { size: 12, bold: true, color: '#3F51B5' });
  }
  const shift = (points) => points.map(([x, y]) => [x + side, y]);
  placed.routes.forEach(({ edge, points }) => {
    out += route(shift(points), { color: numbered ? hues.get(edge.from) : LINE, dash: edge.dashed });
  });
  for (const one of cards) out += one.draw(one.left + side, one.top, one.h);
  let height = placed.height;
  if (groups.length) height = Math.max(height, ...groups.map((group) => Math.max(...cards.filter((one) => one.group === group.id).map((one) => one.top + one.h)) + 18));
  if (numbered) {
    // Numbered in reading order: by the box a line leaves, from the top.
    const from = new Map(cards.map((one) => [one.id, one]));
    const sorted = placed.routes.filter((one) => one.edge.words).sort((a, b) => from.get(a.edge.from).top - from.get(b.edge.from).top
      || from.get(a.edge.from).left - from.get(b.edge.from).left || a.points[0][0] - b.points[0][0]);
    sorted.forEach(({ points }, at) => {
      const [[x, y], [, next]] = shift(points);
      out += badge(at + 1, x, y + Math.sign(next - y) * 14, hues.get(sorted[at].edge.from));
    });
    const key = keyOf(sorted.map(({ edge }) => ({ ...edge, hue: hues.get(edge.from), a: from.get(edge.from).name, b: from.get(edge.to).name })), placed.width + 2 * side);
    out += `<g transform="translate(0 ${round(height + 26)})">${key.out}</g>`;
    height += 26 + key.height;
  } else for (const { edge, label } of placed.routes) if (label) out += tag(edge.lines, label.x + side, label.y, { w: edge.textWidth, tech: edge.techs, fill: inGroup(cards, groups, label.y) ? '#EEF0FA' : PAGE });
  return { width: placed.width + 2 * side, height, out };
}

const inGroup = (cards, groups, y) => groups.some((group) => {
  const members = cards.filter((one) => one.group === group.id);
  return y > Math.min(...members.map((one) => one.top)) - 34 && y < Math.max(...members.map((one) => one.top + one.h)) + 18;
});

function labelled(text, tech, max) {
  const lines = wrap(text, max, 11);
  const techs = tech ? wrap(tech, max, 9.5) : [];
  const w = Math.max(...lines.map((line) => widthOf(line, 11)), ...techs.map((line) => widthOf(line, 9.5))) + 12;
  return { lines, techs, textWidth: w, label: { w: w + 6, h: lines.length * 14 + techs.length * 12.5 + 6 } };
}

/** Who only sends goes above; then each system, the ones that reach others first; everything else below. */
function bandsOf(nodes, edges, groups) {
  const bands = new Map();
  if (!groups.length) {
    for (const node of nodes) bands.set(node.id, 0);
    return bands;
  }
  const home = new Map(nodes.map((node) => [node.id, node.group ?? node.id]));
  const outside = nodes.filter((node) => !node.group);
  const left = groups.map((group) => group.id);
  let band = 1;
  while (left.length) {
    const reached = (id) => edges.filter((edge) => home.get(edge.to) === id && home.get(edge.from) !== id && left.includes(home.get(edge.from))).length;
    const next = left.reduce((best, id) => (reached(id) < reached(best) ? id : best));
    bands.set(next, band++);
    left.splice(left.indexOf(next), 1);
  }
  for (const node of outside) bands.set(node.id, edges.some((edge) => edge.to === node.id && !outsideOnly(edge.from)) ? band : 0);
  function outsideOnly(id) { return outside.some((node) => node.id === id && !edges.some((edge) => edge.to === id)); }
  return bands;
}

function keyOf(rows, width) {
  const columns = Math.max(1, Math.min(3, Math.floor(width / 330)));
  const w = (width - 32 - (columns - 1) * 24) / columns;
  const items = rows.map((row, at) => {
    const heads = wrap(`${row.a} \u2192 ${row.b}`, w - 30, 11, { bold: true });
    const texts = wrap(row.words + (row.tech ? ` (${row.tech})` : ''), w - 30, 11);
    return { at, row, heads, texts, h: (heads.length + texts.length) * 14 + 10 };
  });
  const goal = items.reduce((sum, item) => sum + item.h, 0) / columns;
  let column = 0;
  let y = 0;
  let out = '';
  let height = 0;
  for (const item of items) {
    if (y >= goal && column < columns - 1) {
      column++;
      y = 0;
    }
    const x = 16 + column * (w + 24);
    out += badge(item.at + 1, x + 9, 24 + y, item.row.hue);
    item.heads.forEach((line, i) => { out += words(line, x + 28, 28 + y + i * 14, { size: 11, bold: true }); });
    item.texts.forEach((line, i) => { out += words(line, x + 28, 28 + y + (item.heads.length + i) * 14, { size: 11, color: SOFT }); });
    y += item.h;
    height = Math.max(height, y);
  }
  return { out: box(0, 0, width, height + 24, { edge: '#DDE1F0', r: 14 }) + out, height: height + 24 };
}

const BAD = /fail|reject|cancel|undone|disabled|archived/i;
const GOOD = /^(active|applied|published|fresh|completed|synced)$/i;

export function drawStates({ nodes, edges }) {
  const cards = nodes.map((node) => {
    if (node.name === '[*]') return { ...node, w: 18, h: 18, stretch: false, draw: (x, y) => `<circle cx="${round(x + 9)}" cy="${round(y + 9)}" r="8" fill="#303F9F"/>` };
    if (node.inside) {
      const inner = drawStates(node.inside);
      const w = inner.width + 44;
      return { ...node, w, h: inner.height + 62, draw: (x, y, h) => box(x, y, w, h, { fill: '#EEF0FA', edge: '#9FA8DA', r: 18 })
        + words(node.name, x + 18, y + 24, { size: 13, bold: true, color: '#3F51B5' }) + `<g transform="translate(${round(x + 22)} ${round(y + 40)})">${inner.out}</g>` };
    }
    const texts = node.text ? wrap(node.text, 190, 11) : [];
    const w = Math.max(104, widthOf(node.name, 13, { bold: true }) + 44, ...texts.map((line) => widthOf(line, 11) + 32));
    const [fill, edge, color] = BAD.test(node.name) ? ['#FBEDEF', '#E3AEB8', '#8E2440'] : GOOD.test(node.name) ? ['#E3F4F1', '#8CCBC1', '#00594F'] : ['#FFFFFF', '#9FA8DA', INK];
    const h = 38 + (texts.length ? texts.length * 14 + 6 : 0);
    return { ...node, w, h, stretch: false, draw: (x, y) => box(x, y, w, h, { fill, edge, r: 19, shadow: true, wide: 1.4 })
      + words(node.name, x + w / 2, y + 24, { size: 13, bold: true, color, anchor: 'middle' })
      + texts.map((line, at) => words(line, x + w / 2, y + 41 + at * 14, { size: 11, color: SOFT, anchor: 'middle' })).join('') };
  });
  return connected(cards, edges);
}

export function drawClasses({ nodes, edges }) {
  const cards = nodes.map((node) => {
    const members = node.members.map((line) => ({ fixed: line.includes('{static}'), text: line.replace('{static} ', '') }));
    const notes = node.notes.flatMap((note) => wrap(note, 260, 11));
    const w = Math.max(150, widthOf(node.name, 14, { bold: true }) + 32, widthOf(`${node.kind} ${node.role}`, 10) + 48,
      ...members.map((member) => widthOf(member.text, 11, { mono: true }) + 30), ...notes.map((line) => widthOf(line, 11) + 34));
    const head = 48;
    const body = members.length ? members.length * 17 + 14 : 0;
    const h = head + body + (notes.length ? notes.length * 15 + 16 : 0);
    const abstract = node.kind === 'interface';
    const [fill, color] = { interface: ['#DDF1EE', '#00695C'], enum: ['#FDF0DC', '#8A4B00'], class: ['#E8EAF6', '#303F9F'] }[node.kind];
    const id = `clip-${node.id}`;
    return { ...node, w, h, stretch: false, draw: (x, y) => {
      let out = box(x, y, w, h, { edge: '#C3CAE6', r: 12, shadow: true });
      out += `<clipPath id="${id}"><rect x="${round(x)}" y="${round(y)}" width="${round(w)}" height="${round(h)}" rx="12"/></clipPath><g clip-path="url(#${id})">${box(x, y, w, head, { fill, r: 0 })}`;
      if (notes.length) out += box(x, y + head + body, w, h - head - body, { fill: '#FFF8E6', r: 0 });
      out += `</g>${box(x, y, w, h, { fill: 'none', edge: '#C3CAE6', r: 12 })}`;
      out += words(node.role ? `${node.kind} \u00B7 ${node.role}` : node.kind, x + 15, y + 18, { size: 10, color });
      out += words(node.name, x + 15, y + 36, { size: 14, bold: true, extra: abstract ? ' font-style="italic"' : '' });
      members.forEach((member, at) => { out += words(member.text, x + 15, y + head + 19 + at * 17, { size: 11, mono: true, color: '#39415F', extra: member.fixed ? ' text-decoration="underline"' : '' }); });
      notes.forEach((line, at) => { out += words(line, x + 15, y + head + body + 19 + at * 15, { size: 11, color: '#6B5310' }); });
      return out;
    } };
  });
  return connected(cards, edges);
}

/** Cards, lines, and the words on the lines. */
function connected(cards, edges) {
  const lines = edges.map((edge) => ({ ...edge, label: undefined, ...(edge.label ? labelled(edge.label, '', 150) : {}) }));
  const placed = layout(cards, lines, { pad: 26 });
  let out = '';
  for (const { edge, points } of placed.routes) out += route(points, { dash: edge.dashed, start: edge.start, end: 'end' in edge ? edge.end ?? null : 'arrow' });
  for (const one of cards) out += one.draw(one.left, one.top, one.h);
  for (const { edge, label } of placed.routes) if (label) out += tag(edge.lines, label.x, label.y, { w: edge.textWidth });
  return { width: placed.width, height: placed.height, out };
}

export { escape };
