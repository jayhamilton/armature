# INC-13a: Developer skills that stay true

Spec: [`.work/specs/SPEC-INC-13.md`](../../.work/specs/SPEC-INC-13.md). Branch: `inc/13a-skill-checks`.

## 1. Goal and vision link

The ten skills in `.claude/skills` are how a person or an assistant extends Armature. Nothing checked them, so they could
go on naming things that were gone.

## 2. What was built

- **A check** (`.claude/skills/check/skills.mjs`, in the new *Skills* workflow): every path, file, class, and test a skill
  names must exist. It found two: `armature-add-gadget` told people to run `GadgetLibraryCopiesAgreeTest`, whose check is
  in `GadgetLibraryTest`, and `armature-add-lifecycle` had a shortened path. Both are fixed.
- **A sample MCP server** in `armature-create-capability`, with one read only tool, its two line manifest, and a test.
- **`run-local.sh`** starts it and says how to register it; **`check-manifest.sh`** checks a capability folder without a
  running Armature. `CapabilityFoldersTest` applies the same check to every folder in `capabilities/` in every build.

## 3. Diagrams changed

None.

## 4. Decisions

In the spec: the check has no dependencies, and the manifest check is the backend's own validator.

## 5. Evidence

`skills.test.mjs`, the sample server's `server.test.mjs`, and `CapabilityFoldersTest`. The sample was also registered in
a local Armature, activated, and its tool called, with a test that was not kept because it needs Node beside the backend.

## 6. Not done and why

- **The check reads names, not meaning.** A skill whose steps are wrong but whose names are right passes.
- **Publishing the skills outside this repository** is not decided.

## 7. Next part's entry criteria

13b needs a local model.
