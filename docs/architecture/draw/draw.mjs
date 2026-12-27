#!/usr/bin/env node
// Draws every docs/**/*.puml as an .svg next to it (ADR-0013). The PlantUML source says what a diagram shows; this
// program decides how it looks.
//
//   node docs/architecture/draw/draw.mjs            draw them all
//   node docs/architecture/draw/draw.mjs --check    fail if a committed drawing is not what its source gives
import { readdirSync, readFileSync, writeFileSync, existsSync } from 'node:fs';
import { dirname, join, relative } from 'node:path';
import { fileURLToPath } from 'node:url';
import { drawClasses, drawGraph, drawStates } from './boxes.mjs';
import { drawModules } from './modules.mjs';
import { parse } from './parse.mjs';
import { drawSequence } from './sequence.mjs';
import { page } from './svg.mjs';

const ROOT = join(dirname(fileURLToPath(import.meta.url)), '..', '..', '..');
/** One way to draw each kind of diagram; a new kind is a new entry. */
const DRAWERS = { graph: drawGraph, modules: drawModules, sequence: drawSequence, state: drawStates, class: drawClasses };

function sources(folder) {
  return readdirSync(folder, { withFileTypes: true }).flatMap((entry) => {
    if (entry.name === 'node_modules' || entry.name === 'build') return [];
    const path = join(folder, entry.name);
    return entry.isDirectory() ? sources(path) : entry.name.endsWith('.puml') ? [path] : [];
  }).sort();
}

export function draw(path) {
  const file = relative(ROOT, path).replaceAll('\\', '/');
  const read = (from, name) => parse(readFileSync(from, 'utf8'), name, (beside) => read(join(dirname(from), beside), beside));
  const diagram = read(path, file);
  const { width, height, out, title = diagram.title } = DRAWERS[diagram.kind](diagram);
  return page({ title, about: diagram.about, width, height, file }, out);
}

const check = process.argv.includes('--check');
let stale = 0;
const files = sources(join(ROOT, 'docs'));
for (const path of files) {
  const target = path.replace(/\.puml$/, '.svg');
  const svg = draw(path);
  if (!check) writeFileSync(target, svg);
  else if (!existsSync(target) || readFileSync(target, 'utf8').replaceAll('\r\n', '\n') !== svg) {
    console.log(`${existsSync(target) ? 'STALE  ' : 'MISSING'}  ${relative(ROOT, target)} (run docs/architecture/render.sh)`);
    stale++;
  }
}
if (stale) process.exit(1);
console.log(check ? `All ${files.length} drawings match their sources` : `Drew ${files.length} diagrams`);
