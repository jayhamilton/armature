# SPEC-INC-13: Skills

Status: **asked for by the owner on 2026-12-27,** after an assessment of skills as a way to extend Armature.

## Goal and vision outcome

**Extension without a release.** A service can already bring data, gadgets, commands, tools, and help. It cannot bring
know how: the steps a person who knows the service would take. This increment first makes the skills for building
Armature trustworthy, then measures the assistant as it is, then tries one skill for the assistant and measures again.

## Scope of 13a: the developer skills

1. **A check in CI** (`.claude/skills/check`) that every skill names only files, classes, and tests that exist, and has
   valid front matter. It runs on every push, because any rename can make a skill stale.
2. **`armature-create-capability`** gets what the plan promised it: a sample MCP server with a test, a script that starts
   it, and a script that checks a manifest with the rules registration applies.

Out of scope: publishing the skills outside this repository, and new skills.

## Scope of 13b: the baseline

1. **`ToolSelectionEvaluation` works again.** It had never been run, and stopped at its first step.
2. **Prompts about service data and about an outage,** written before any skill exists, scored by what is read and by
   what the reply says.
3. **A recorded baseline** on the default local model.

## Scope of 13c: one skill for the assistant

1. **`contributes.skills`** in the capability manifest: a `SKILL.md` and the words that call for it.
2. **One skill,** for an outage, contributed by the Fiber demo capability.
3. **The same measurement again,** and a recommendation to the owner: keep it, change it, or take it out.
4. **A line in the chat** under a reply a skill was given for, naming whose it was.

Out of scope: skills with scripts, skills written in the app, and skills read from MCP servers.

## Decisions taken

1. **The check is a script with no dependencies,** not a backend test: the backend's checks do not run when only a web
   file changes.
2. **The manifest check runs the backend's own validator,** so it cannot disagree with registration. It needs Java, which
   a second implementation in another language would avoid at the cost of drifting.
3. **The outage requests were written before the skill,** and the skill's words were not changed to fit them.
4. **Armature chooses the skill by words,** not the model, and gives at most one (ADR-0035).
5. **Skills come only from trusted capabilities,** as text of at most 3,000 characters. The Fiber demo capability becomes
   `trusted` for this; it has no tools or apps, so nothing else changes for it.
6. **Skills stay.** The owner decided on 2026-12-27, on the measurement, with two changes first: the skill reworded, and
   the chat saying when a skill was given.
