// Fails the build when a problem in docs/help/problems has no published page at the path its `type`
// URI names, or the page does not carry that URI in its JSON-LD (plan, "User guide site").
import { existsSync, readdirSync, readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const help = fileURLToPath(new URL('../../help/problems/', import.meta.url));
const build = fileURLToPath(new URL('../build/', import.meta.url));
const BASE = 'https://jayhamilton.github.io/armature/problems/';
const failures = [];

for (const file of readdirSync(help).filter((name) => name.endsWith('.md'))) {
  const slug = file.slice(0, -3);
  const type = readFileSync(help + file, 'utf8').match(/^type:\s*(\S+)/m)?.[1];
  if (type !== BASE + slug) {
    failures.push(`${file}: type is ${type}, expected ${BASE + slug}`);
    continue;
  }
  const page = `${build}problems/${slug}.html`;
  if (!existsSync(page)) {
    failures.push(`${file}: no page at problems/${slug}.html`);
  } else if (!readFileSync(page, 'utf8').includes(`"@id":"${type}"`)) {
    failures.push(`problems/${slug}.html: no JSON-LD naming ${type}`);
  }
}

if (failures.length) {
  console.error(failures.join('\n'));
  process.exit(1);
}
console.log(`Every problem type has its page (${readdirSync(help).filter((n) => n.endsWith('.md')).length}).`);
