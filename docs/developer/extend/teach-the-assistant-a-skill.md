---
title: Add an assistant skill
description: Optionally give the assistant your service's know how, the steps for a kind of request, as a SKILL.md inside a trusted capability.
topic: task
---

# Add an assistant skill

An **assistant skill** is an optional part of a capability, not a separate way to extend Armature. A capability already
gives the assistant data views, tools, and help, and works fully without a skill. A skill adds only the order to use
them in: the steps someone who knows your service would take for one kind of request. It is a `SKILL.md` in the open
Agent Skills format, listed under the capability's `contributes.skills` with the words that call for it
([ADR-0035](https://github.com/jayhamilton/armature/blob/main/docs/adr/0035-skills-only-from-trusted-capabilities.md)).

Add one only when the assistant has what it needs but uses it in the wrong order. The demo's Hosting capability measured
this: with its skill `investigate-slowdown`, slowdown requests went from 10 to 16 right answers of 18, and nothing else
changed ([tool selection](https://github.com/jayhamilton/armature/blob/main/docs/agent/tool-selection.md)). If the
assistant is missing data or a tool, a skill will not help: add a data view or tool to the capability instead.

An assistant skill runs inside Armature. It is not one of the repository's Claude Code skills in `.claude/skills`, which
help a coding assistant write an extension and are never loaded by Armature
([Ways to extend Armature](ways-to-extend.md#claude-code-skills-help-while-you-build)).

## Before you start

- A capability that already works without the skill: its data views, tools, and help answer when asked one at a time
  ([Write a capability](write-a-capability.md)).
- The capability must be `trust: trusted`. Below that, a manifest with skills is refused.
- `engines.armature` must allow `^1.4.0`, the first contract with skills.

## Steps

1. **Write the steps** in `skills/<name>/SKILL.md` inside the capability's folder: front matter with `name` (the same
   name the manifest gives it) and a `description` of up to 1,024 characters, then at most 3,000 characters of steps.
   Name data views and tools by their ids, say what to do when one is missing, and say what not to claim. The demo's
   [`investigate-slowdown`](https://github.com/jayhamilton/armature/blob/main/capabilities/hosting/skills/investigate-slowdown/SKILL.md)
   is a model:

   ```markdown
   ---
   name: investigate-slowdown
   description: Finds out why the online store is slow and who can help. Use when someone reports a slowdown or asks why the site is slow or down.
   ---

   1. Read the data view `site-speed` with answer_with_gadget. If it is not Slow, say the site is fast and stop.
   2. Call status_map_list_incidents for the cause and the area. If that tool is not offered, leave the cause out.
   ...
   ```

2. **List it in the manifest** with the words that call for it. Use single words people use only for this kind of
   request; a common word gives the skill to requests that do not need it.

   ```json
   "trust": "trusted",
   "engines": { "armature": "^1.4.0" },
   "contributes": {
     "skills": [
       { "name": "investigate-slowdown", "words": ["slowdown", "slow", "down", "offline", "broken"],
         "path": "skills/investigate-slowdown/SKILL.md" }
     ]
   }
   ```

   A manifest sent over HTTP carries the file inline as `markdown` instead of `path`.
3. **Check it** without a running Armature:
   `.claude/skills/armature-create-capability/scripts/check-manifest.sh <folder>` applies the rules registration does.
4. **Register it** as a Capability Admin, as for any capability. The Capabilities tab lists *1 assistant skill* in what it
   **Adds**.
5. **Ask a question with one of its words**, signed in. A line under the reply says *The assistant was given steps by
   &lt;capability&gt; for this answer (&lt;skill&gt;)*, and the backend log records the choice.

## Result

Requests with one of the skill's words get its steps in that turn's prompt. When several skills match, only the one with
the most of its words in the request is given. Disabling or removing the capability takes the skill away.

## How a skill is chosen and kept safe

- **Armature chooses, not the model.** `AssistantSkills` matches the request's words before the model is asked, so the
  same request always gets the same skill and a small model has no extra tool to confuse.
- **Text only.** Scripts and other files beside a `SKILL.md` are never read.
- **No new powers.** The skill adds no tool and no permission. The prompt says so, and the server's checks enforce it:
  the assistant still acts as the person, and a proposed board still waits for them to apply it.
- **Never silent.** The chat names the skill under every reply it was given for.

## If it is refused

Registration answers [The capability manifest is not valid](/problems/capability-manifest-invalid)
with a JSON Pointer to each problem: a capability below `trusted`, front matter whose `name` differs from the manifest's,
a missing description, or steps longer than 3,000 characters.

## Related topics

- [Ways to extend Armature](ways-to-extend.md)
- [Write a capability](write-a-capability.md)
- [Manifest reference: `contributes.skills`](https://github.com/jayhamilton/armature/blob/main/docs/extension/manifest-reference.md#contributesskills)
- [Assistant skills](/concepts/assistant-skills), in the user guide
