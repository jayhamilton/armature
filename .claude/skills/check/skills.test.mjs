import assert from "node:assert/strict";
import { test } from "node:test";

import { problems } from "./skills.mjs";

const has = {
  path: (path) => path === "docs/plan",
  file: (name) => ["Real.java", "RealTest.java", "real.ts"].includes(name),
  word: (word) => word === "RealThing",
};
const skill = (body, name = "a-skill", description = "Does it.") =>
  `---\nname: ${name}\ndescription: ${description}\n---\n\n${body}\n`;

test("a skill that names only what exists has no problems", () => {
  const body = "Read `docs/plan/`, `real.ts`, `RealThing.of`, `docs/<slug>.md`, `String`, and `./mvnw test -Dtest=RealTest -Dx=1`.";
  assert.deepEqual(problems("a-skill", skill(body), has), []);
});

test("a missing path, file, type, or test is a problem", () => {
  const body = "See `docs/gone`, `gone.ts`, `GoneThing`, `GoneThing.of`, and `./mvnw test -Dtest=RealTest,GoneTest`.";
  assert.deepEqual(problems("a-skill", skill(body), has), [
    "names no file or folder: docs/gone",
    "names no file: gone.ts",
    "names nothing in the repository: GoneThing",
    "names nothing in the repository: GoneThing",
    "names no test: GoneTest",
  ]);
});

test("the front matter must name the folder and describe the skill", () => {
  assert.deepEqual(problems("a-skill", "# No front matter", has), ["has no front matter"]);
  assert.equal(problems("a-skill", skill("", "other"), has).length, 1);
  assert.equal(problems("a-skill", skill("", "a-skill", "x".repeat(1025)), has).length, 1);
});
