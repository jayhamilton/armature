// Copies the help pages the help panels show from docs/help (their one home) into a host's static assets, where a
// panel fetches assets/help/<topic>.md:
//
// - docs/help/gadgets/<slug>.md to <destination>/<slug>.md, a gadget's help (INC-01a);
// - docs/help/settings/<slug>.md to <destination>/settings/<slug>.md, the help on each tab of the Settings dialog.
//
// The copy is git ignored.
//
// Usage, from a host directory: node ../copy-gadget-help.mjs <destination>
import { cpSync, mkdirSync, readdirSync, rmSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const destination = process.argv[2];
if (!destination) {
  console.error('usage: node ../copy-gadget-help.mjs <destination>');
  process.exit(1);
}

const help = resolve(dirname(fileURLToPath(import.meta.url)), '../../docs/help');
const target = resolve(process.cwd(), destination);

/** Copies every page of one help section into one folder of the destination. */
function copySection(section, into) {
  const source = join(help, section);
  mkdirSync(into, { recursive: true });
  const pages = readdirSync(source).filter((name) => name.endsWith('.md'));
  for (const page of pages) {
    cpSync(join(source, page), join(into, page));
  }
  return pages.length;
}

rmSync(target, { recursive: true, force: true });
const gadgets = copySection('gadgets', target);
const settings = copySection('settings', join(target, 'settings'));
console.log(`Copied ${gadgets} gadget and ${settings} Settings help pages to ${destination}`);
