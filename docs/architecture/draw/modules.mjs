// Draws what Spring Modulith's Documenter writes. Its arrows are too many for a picture of boxes and lines, so:
// one module becomes what it reaches, grouped by how; the overview leaves out arrows a longer path implies; and the
// complete map becomes a grid.
import { card } from './boxes.mjs';
import { layout } from './layout.mjs';
import { INK, SOFT, LINE, box, route, words } from './svg.mjs';
import { round, widthOf } from './text.mjs';

const KINDS = {
  uses: { name: 'Uses', color: '#3F51B5', about: 'calls its published types' },
  'listens to': { name: 'Listens to', color: '#A14A00', about: 'reacts to its events' },
  'depends on': { name: 'Depends on', color: '#607D8B', about: 'shares its types or annotations' },
};

export function drawModules({ nodes, edges, title }) {
  for (const edge of edges) if (!KINDS[edge.label]) throw new Error(`Unknown kind of dependency: ${edge.label}`);
  const one = nodes.find((node) => node.name === title);
  if (one) return { ...focus(one, nodes, edges), title: `Backend module: ${title}` };
  return edges.length > 60 ? { ...grid(nodes, edges), title: 'Every backend module, and what it needs' } : overview(nodes, edges);
}

function focus(module, nodes, edges) {
  const mine = edges.filter((edge) => edge.from === module.id);
  const names = new Map(nodes.map((node) => [node.id, node.name]));
  const center = card({ ...module, tech: '', look: 'accent', text: mine.length ? `Reaches ${count(new Set(mine.map((edge) => edge.to)).size, 'module')}` : 'Reaches no other module' }, 200);
  const columns = Object.entries(KINDS).map(([kind, look]) => ({ look, to: mine.filter((edge) => edge.label === kind).map((edge) => names.get(edge.to)) }))
    .filter((column) => column.to.length);
  const W = 196;
  const width = Math.max(200, columns.length * W + (columns.length - 1) * 24);
  let out = '';
  let height = center.h;
  const top = center.h + 56;
  columns.forEach((column, at) => {
    const x = (width - (columns.length * W + (columns.length - 1) * 24)) / 2 + at * (W + 24);
    const h = 58 + column.to.length * 38;
    const middle = x + W / 2;
    const points = Math.abs(middle - width / 2) < 1 ? [[middle, center.h], [middle, top]]
      : [[width / 2, center.h], [width / 2, center.h + 26], [middle, center.h + 26], [middle, top]];
    out += route(points, { color: LINE });
    out += box(x, top, W, h, { fill: '#FFFFFF', edge: '#D5DAEE', r: 14, shadow: true });
    out += `<circle cx="${round(x + 20)}" cy="${round(top + 22)}" r="5" fill="${column.look.color}"/>` + words(column.look.name, x + 32, top + 26, { size: 13, bold: true, color: column.look.color });
    out += words(column.look.about, x + 15, top + 43, { size: 10, color: SOFT });
    column.to.forEach((name, i) => {
      out += box(x + 12, top + 54 + i * 38, W - 24, 31, { fill: '#F1F3FB', r: 9 }) + words(name, x + 24, top + 74 + i * 38, { size: 12.5, bold: true });
    });
    height = Math.max(height, top + h);
  });
  out += center.draw((width - center.w) / 2, 0, center.h);
  return { width, height, out };
}

const count = (n, what) => `${n} ${what}${n === 1 ? '' : 's'}`;

/** One line per pair of modules, without the pairs a longer path already joins. */
function overview(nodes, edges) {
  const pairs = [...new Map(edges.map((edge) => [`${edge.from} ${edge.to}`, edge])).values()];
  const next = (id) => pairs.filter((pair) => pair.from === id).map((pair) => pair.to);
  const reaches = (from, to, seen = new Set()) => next(from).some((id) => id === to || (!seen.has(id) && seen.add(id) && reaches(id, to, seen)));
  const kept = pairs.filter((pair) => !next(pair.from).some((id) => id !== pair.to && reaches(id, pair.to)));
  const joined = new Set(pairs.flatMap((pair) => [pair.from, pair.to]));
  const cards = nodes.filter((node) => joined.has(node.id)).map((node) => card({ ...node, tech: '', look: 'plain' }, 176));
  const alone = nodes.filter((node) => !joined.has(node.id)).map((node) => card({ ...node, tech: '', look: 'external', text: 'uses only the foundations' }, 200));
  const placed = layout(cards, kept.map(({ from, to }) => ({ from, to })));
  let out = '';
  for (const { points } of placed.routes) out += route(points, { color: '#5C6BC0' });
  for (const node of cards) out += node.draw(node.left, node.top, node.h);
  let height = placed.height + 30;
  const width = Math.max(placed.width, alone.length * 216 - 16);
  alone.forEach((node, at) => { out += node.draw((width - alone.length * 216 + 16) / 2 + at * 216, height, node.h); });
  if (alone.length) height += Math.max(...alone.map((node) => node.h)) + 30;
  for (const line of ['An arrow points at a module the other one needs. Where a longer path already',
    `leads there, the direct arrow is left out (${pairs.length - kept.length} of ${pairs.length}); the complete map shows every one.`]) {
    out += words(line, width / 2, height, { size: 11.5, color: SOFT, anchor: 'middle' });
    height += 17;
  }
  return { width, height: height - 8, out };
}

/** Every module against every module: a mark where the row needs the column. */
function grid(nodes, edges) {
  const depth = new Map();
  const deep = (id) => {
    if (!depth.has(id)) {
      depth.set(id, 0);
      depth.set(id, Math.max(0, ...edges.filter((edge) => edge.to === id).map((edge) => deep(edge.from) + 1)));
    }
    return depth.get(id);
  };
  nodes.forEach((node) => deep(node.id));
  const sorted = [...nodes].sort((a, b) => depth.get(a.id) - depth.get(b.id) || a.name.localeCompare(b.name, 'en'));
  const CELL = 32;
  const left = Math.max(...sorted.map((node) => widthOf(node.name, 12.5, { bold: true }))) + 26;
  const top = left - 6;
  const size = sorted.length * CELL;
  let out = box(left, top, size, size, { edge: '#D5DAEE', r: 10, shadow: true });
  sorted.forEach((node, at) => {
    const y = top + at * CELL;
    if (at % 2 === 0) out += `<rect x="0" y="${round(y)}" width="${round(left + size)}" height="${CELL}" fill="#3F51B5" opacity="0.045"/>`;
    if (at % 2 === 0) out += `<rect x="${round(left + at * CELL)}" y="${round(top)}" width="${CELL}" height="${size}" fill="#3F51B5" opacity="0.045"/>`;
    out += words(node.name, left - 12, y + 20.5, { size: 12.5, bold: true, anchor: 'end' });
    out += `<g transform="translate(${round(left + at * CELL + 20)} ${round(top - 10)}) rotate(-90)">${words(node.name, 0, 0, { size: 12.5, bold: true })}</g>`;
    out += box(left + at * CELL + 5, y + 5, CELL - 10, CELL - 10, { fill: '#DDE1F0', r: 5 });
  });
  sorted.forEach((row, r) => sorted.forEach((column, c) => {
    const kinds = Object.keys(KINDS).filter((kind) => edges.some((edge) => edge.from === row.id && edge.to === column.id && edge.label === kind));
    kinds.forEach((kind, at) => {
      out += `<circle cx="${round(left + c * CELL + CELL / 2 + (at - (kinds.length - 1) / 2) * 12)}" cy="${round(top + r * CELL + CELL / 2)}" r="5" fill="${KINDS[kind].color}"/>`;
    });
  }));
  let x = left;
  const y = top + size + 30;
  for (const look of Object.values(KINDS)) {
    const text = `${look.name}: ${look.about}`;
    out += `<circle cx="${round(x + 6)}" cy="${round(y - 4)}" r="5" fill="${look.color}"/>` + words(text, x + 17, y, { size: 11.5, color: INK });
    x += widthOf(text, 11.5) + 44;
  }
  out += words('Read across: the module on the left needs the one above the mark.', left, y + 22, { size: 11.5, color: SOFT });
  return { width: Math.max(left + size, x), height: y + 28, out };
}
