/**
 * Checks the skills in .claude/skills against the repository (SPEC-INC-13, 13a), so a skill cannot go on naming a file,
 * class, or test that was renamed or removed. Run it with `node .claude/skills/check/skills.mjs`; it needs no install.
 */
import { execFileSync } from "node:child_process";
import { existsSync, readdirSync, readFileSync } from "node:fs";
import { basename, dirname, join, resolve } from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";

const REPO = resolve(dirname(fileURLToPath(import.meta.url)), "../../..");

/** Repository paths: a top level folder, then at least one more part. */
const PATH = /^(?:\.claude|\.github|\.work|backend|capabilities|contracts|docs|web)\/\S+$/;
const FILE = /^[\w-]+(?:\.[\w-]+)*\.(?:java|json|jsonc|md|mdx|mjs|http|puml|sh|ts|tsx|ya?ml)$/;
/** A class or component, optionally with one member: two or more capitalized parts, so plain words do not count. */
const TYPE = /^([A-Z][a-z0-9]+(?:[A-Z][A-Za-z0-9]*)+)(?:\.\w+)?$/;

/** What is wrong with one skill's text, given `has.path`, `has.file`, and `has.word` to look the repository up with. */
export function problems(folder, text, has) {
  const found = [];
  const front = /^---\r?\n([\s\S]*?)\r?\n---\r?\n/.exec(text);
  if (!front) {
    return ["has no front matter"];
  }
  const member = (name) => new RegExp(`^${name}:[ \\t]*(.+)$`, "m").exec(front[1])?.[1].trim();
  const name = member("name");
  if (name !== folder) {
    found.push(`is named "${name}", not after its folder "${folder}"`);
  }
  if (!/^[a-z0-9]+(-[a-z0-9]+)*$/.test(folder) || folder.length > 64) {
    found.push("needs a folder name of lower case words joined by hyphens, at most 64 characters");
  }
  const description = member("description") ?? "";
  if (description.length === 0 || description.length > 1024) {
    found.push(`needs a description of 1 to 1024 characters, not ${description.length}`);
  }
  for (const quoted of new Set([...text.matchAll(/`([^`\n]+)`/g)].map((match) => match[1]))) {
    for (const test of quoted.matchAll(/-Dtest=([\w,]+)(?![\w*])/g)) {
      test[1].split(",").filter((each) => !has.file(`${each}.java`)).forEach((each) => found.push(`names no test: ${each}`));
    }
    const token = quoted.replace(/[/:]$/, "");
    // A placeholder (<slug>, *, ${x}) or a command is not one thing that can be looked up.
    if (/[<>*{}$\s]/.test(token)) {
      continue;
    }
    if (PATH.test(token)) {
      if (!has.path(token)) {
        found.push(`names no file or folder: ${token}`);
      }
    } else if (FILE.test(token)) {
      if (!has.file(token)) {
        found.push(`names no file: ${token}`);
      }
    } else {
      const type = TYPE.exec(token)?.[1];
      if (type && !has.word(type)) {
        found.push(`names nothing in the repository: ${type}`);
      }
    }
  }
  return found;
}

/** Looks names up in what git tracks or would track, leaving the skills out: a skill naming a thing does not make it exist. */
function repository() {
  const git = (...args) => execFileSync("git", args, { cwd: REPO, encoding: "utf8", maxBuffer: 1 << 28 });
  const files = git("ls-files", "--cached", "--others", "--exclude-standard").split("\n").filter(Boolean);
  const names = new Set(files.map((file) => basename(file)));
  const words = new Set();
  for (const file of files) {
    if (/\.(java|json|md|mdx|tsx?|ya?ml|properties)$/.test(file) && !file.startsWith(".claude/")
        && !file.endsWith("package-lock.json") && existsSync(join(REPO, file))) {
      for (const [word] of readFileSync(join(REPO, file), "utf8").matchAll(/\b[A-Z][A-Za-z0-9]+\b/g)) {
        words.add(word);
      }
    }
  }
  return { path: (path) => existsSync(join(REPO, path)), file: (name) => names.has(name), word: (word) => words.has(word) };
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const has = repository();
  const skills = readdirSync(join(REPO, ".claude/skills"), { withFileTypes: true })
    .filter((entry) => entry.isDirectory() && existsSync(join(REPO, ".claude/skills", entry.name, "SKILL.md")))
    .map((entry) => entry.name);
  let wrong = 0;
  for (const skill of skills) {
    for (const problem of problems(skill, readFileSync(join(REPO, ".claude/skills", skill, "SKILL.md"), "utf8"), has)) {
      console.error(`${skill} ${problem}`);
      wrong++;
    }
  }
  console.log(`${skills.length} skills checked, ${wrong} problems`);
  process.exitCode = wrong > 0 || skills.length === 0 ? 1 : 0;
}
