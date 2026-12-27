// Draws a sequence: a column per participant and a numbered step per message. A long one is cut at its sections into
// panels, each with only the participants it needs, so the words stay large enough to read.
import { LOOKS, INK, SOFT, PAGE, badge, box, icon, iconFor, route, words } from './svg.mjs';
import { round, widthOf, wrap } from './text.mjs';

/** More participants than this in one panel make its words too small on a page. */
const ACROSS = 7;
const REPLY = '#00796B';
const ASK = '#3F51B5';

export function drawSequence({ people, steps }) {
  const panels = [];
  for (const step of steps) {
    if (step.type === 'section' || !panels.length) panels.push({ title: step.type === 'section' ? step.text : '', steps: [] });
    if (step.type !== 'section') panels.at(-1).steps.push(step);
  }
  const counter = { at: 0 };
  const drawn = panels.flatMap(cut).map((panel) => {
    const used = new Set(panel.steps.flatMap((step) => [step.from, step.to]));
    return { ...panel, ...drawPanel(people.filter((person) => used.has(person.id)), panel.steps, counter) };
  });
  const width = Math.max(...drawn.map((panel) => panel.width));
  let y = 0;
  let out = '';
  drawn.forEach((panel) => {
    if (drawn.length > 1) {
      const lines = panel.title ? 40 : 14;
      out += box(0, y, width + 40, panel.height + lines + 18, { fill: '#FFFFFF', edge: '#DDE1F0', r: 16 });
      if (panel.title) out += words(panel.title, 20, y + 26, { size: 14.5, bold: true, color: '#3F51B5' });
      out += `<g transform="translate(20 ${round(y + lines)})">${panel.out.replaceAll(PAGE, '#FFFFFF')}</g>`;
      y += panel.height + lines + 18 + 20;
    } else {
      out += panel.out;
      y += panel.height + 20;
    }
  });
  return { width: drawn.length > 1 ? width + 40 : width, height: y - 20, out };
}

/** Cuts a panel with too many participants into parts, in order, never inside a choice. */
function cut(panel) {
  const inside = (steps) => new Set(steps.flatMap((step) => [step.from, step.to]).filter(Boolean));
  if (inside(panel.steps).size <= ACROSS) return [panel];
  // What has to stay together: a whole choice, or a step with the note that follows it.
  const units = [];
  let depth = 0;
  for (const step of panel.steps) {
    if (units.length && (depth || step.type === 'note')) units.at(-1).push(step);
    else units.push([step]);
    if (step.type === 'alt') depth++;
    if (step.type === 'end') depth--;
  }
  const parts = [[]];
  for (const unit of units) {
    if (parts.at(-1).length && inside([...parts.at(-1), ...unit]).size > ACROSS) parts.push([]);
    parts.at(-1).push(...unit);
  }
  // A part of a step or two is not worth its own row of participants.
  for (let at = parts.length - 1; at > 0; at--) {
    if (parts[at].length <= 3 && inside([...parts[at - 1], ...parts[at]]).size <= ACROSS + 1) parts[at - 1].push(...parts.splice(at, 1)[0]);
  }
  if (parts.length === 1) return [panel];
  return parts.map((steps, at) => ({ steps, title: [panel.title, `Part ${at + 1} of ${parts.length}`].filter(Boolean).join(', ').replace(/, Part/, ', part') }));
}

function drawPanel(people, steps, counter) {
  const at = new Map(people.map((person, index) => [person.id, index]));
  const heads = people.map((person) => {
    const names = wrap(person.name.replace(/,$/, ''), 128, 12.5, { bold: true });
    const unders = person.under.map((line, i) => (i === 0 && person.name.endsWith(',') ? `with ${line}` : line)).flatMap((line) => wrap(line, 136, 10));
    const w = Math.max(96, ...names.map((line) => widthOf(line, 12.5, { bold: true }) + 24), ...unders.map((line) => widthOf(line, 10) + 24));
    return { person, names, unders, w, h: 34 + names.length * 15 + unders.length * 12.5 };
  });
  const headHeight = Math.max(...heads.map((head) => head.h));

  // Wide enough for the boxes, then for the words of each step.
  const gaps = people.map((_, index) => (index ? (heads[index - 1].w + heads[index].w) / 2 + 16 : 0));
  let right = heads.at(-1).w / 2;
  let left = heads[0].w / 2;
  for (const step of steps) {
    if (step.type !== 'message') continue;
    const [from, to] = [at.get(step.from), at.get(step.to)];
    const widest = Math.max(...step.text.split('\\n').flatMap((part) => part.split(' ')).map((word) => Math.min(150, widthOf(word, 11.5))));
    const total = Math.max(...step.text.split('\\n').map((part) => widthOf(part, 11.5)));
    if (from === to) {
      const need = Math.min(Math.max(widest, total), 170) + 46;
      if (from === people.length - 1) right = Math.max(right, need);
      else gaps[from + 1] = Math.max(gaps[from + 1], need);
    } else {
      const [low, high] = [Math.min(from, to), Math.max(from, to)];
      const need = Math.max(widest, Math.min(total, 150)) + 44;
      const have = gaps.slice(low + 1, high + 1).reduce((sum, gap) => sum + gap, 0);
      if (have < need) for (let gap = low + 1; gap <= high; gap++) gaps[gap] += (need - have) / (high - low);
    }
  }
  const xs = [];
  gaps.forEach((gap, index) => xs.push(index ? xs[index - 1] + gap : left));

  let y = headHeight + 20;
  let out = '';
  const frames = [];
  for (const step of steps) {
    if (step.type === 'message') {
      const [a, b] = [xs[at.get(step.from)], xs[at.get(step.to)]];
      const number = ++counter.at;
      const color = step.reply ? REPLY : ASK;
      if (a === b) {
        const room = (at.get(step.from) === people.length - 1 ? right : gaps[at.get(step.from) + 1]) - 40;
        const lines = wrap(step.text, room, 11.5);
        const w = Math.max(...lines.map((line) => widthOf(line, 11.5))) + 20;
        const h = lines.length * 15 + 12;
        out += box(a + 13, y, w, h, { fill: '#E8EAF6', r: 8 });
        lines.forEach((line, i) => { out += words(line, a + 23, y + 17 + i * 15, { size: 11.5 }); });
        out += badge(number, a, y + 14, color);
        y += h + 16;
      } else {
        const way = Math.sign(b - a);
        const lines = wrap(step.text, Math.abs(b - a) - 36, 11.5);
        const w = Math.max(...lines.map((line) => widthOf(line, 11.5)));
        const x = way > 0 ? a + 15 : b + 17;
        out += `<rect x="${round(x - 3)}" y="${round(y - 1)}" width="${round(w + 6)}" height="${lines.length * 15 + 1}" fill="${PAGE}"/>`;
        lines.forEach((line, i) => { out += words(line, x, y + 11 + i * 15, { size: 11.5 }); });
        const level = y + lines.length * 15 + 8;
        out += route([[a, level], [b - way, level]], { color, dash: step.reply }) + badge(number, a, level, color);
        y = level + 21;
      }
    } else if (step.type === 'note') {
      const [a, b] = [xs[at.get(step.from)], xs[at.get(step.to)]].sort((one, two) => one - two);
      const beside = step.side === 'right of';
      const last = xs.at(-1) + right;
      const w = beside ? 210 : Math.max(b - a + 60, 230);
      const x = Math.max(0, Math.min(beside ? a + 13 : (a + b) / 2 - w / 2, last - w));
      const lines = wrap(step.text, w - 24, 11.5);
      const h = lines.length * 15 + 16;
      out += box(x, y, w, h, { fill: '#FFF8E6', edge: '#EBD59B', r: 9 });
      lines.forEach((line, i) => { out += words(line, x + 12, y + 19 + i * 15, { size: 11.5, color: '#6B5310' }); });
      y += h + 16;
    } else if (step.type === 'alt') {
      frames.push({ top: y, marks: [{ y, text: step.text }] });
      y += 32;
    } else if (step.type === 'else') {
      frames.at(-1).marks.push({ y, text: step.text });
      y += 32;
    } else if (step.type === 'end') {
      frames.at(-1).bottom = y;
      y += 14;
    }
  }
  const width = xs.at(-1) + right;
  let back = '';
  for (const frame of frames) {
    back += box(0, frame.top, width, frame.bottom - frame.top, { fill: '#F4F5FB', edge: '#B9C0E3', r: 12 });
    frame.marks.forEach((mark, i) => {
      if (i) back += `<path d="M0 ${round(mark.y)}H${round(width)}" stroke="#B9C0E3" stroke-dasharray="5 4"/>`;
      const text = `${i ? 'Otherwise' : 'If'}: ${mark.text}`;
      back += box(10, mark.y + 8, widthOf(text, 11, { bold: true }) + 20, 20, { fill: '#D9DDF2', r: 10 }) + words(text, 20, mark.y + 22, { size: 11, bold: true, color: '#303F9F' });
    });
  }
  let lines = '';
  heads.forEach((head, index) => {
    const x = xs[index];
    lines += `<path d="M${round(x)} ${round(headHeight)}V${round(y)}" stroke="#C2C8E2" stroke-width="1.4"/>`;
    const human = head.person.kind === 'actor' || /^(Client|User)$/.test(head.person.name);
    const look = LOOKS[human ? 'person' : head.person.kind === 'database' ? 'store' : 'plain'];
    lines += box(x - head.w / 2, 0, head.w, headHeight, { fill: look.fill, edge: look.edge, r: 11, shadow: true });
    lines += icon(iconFor({ name: head.person.name, look: human ? 'person' : head.person.kind === 'database' ? 'store' : 'plain' }), x - 8, 9, 16, look.icon);
    head.names.forEach((line, i) => { lines += words(line, x, 40 + i * 15, { size: 12.5, bold: true, color: look.ink, anchor: 'middle' }); });
    head.unders.forEach((line, i) => { lines += words(line, x, 39 + head.names.length * 15 + i * 12.5, { size: 10, color: look.soft, anchor: 'middle' }); });
  });
  return { width, height: y, out: back + lines + out };
}

export { INK, SOFT };
