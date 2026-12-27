# INC-13c: One skill for the assistant

Spec: [`.work/specs/SPEC-INC-13.md`](../../.work/specs/SPEC-INC-13.md). Branch: `inc/13c-assistant-skill`.

## 1. Goal and vision link

**Extension without a release.** A service can now also bring know how: the steps to take for some requests. This is a
trial of one skill, measured before and after.

## 2. What was built

- **`contributes.skills`:** a `SKILL.md` and the words that call for it, from `trusted` capabilities only. Registration
  checks the front matter, the words, and the length.
- **`AssistantSkills`:** picks at most one skill by the words in the request and adds its steps to that turn's prompt. Only
  for someone signed in. The choice is written to the log.
- **The Fiber capability's `investigate-outage`:** read the line, the cause, and the crews, then say all three.
- **The Capabilities page** lists "1 assistant skill" with what a service adds, in both hosts.
- **The chat says so:** under a reply a skill was given for, "The assistant was given steps by Fiber for this answer
  (investigate-outage)." It says given, not followed, because the model may not follow them.
- **Contract version 1.4.0** (`engines.armature`), so an older Armature refuses a manifest that needs skills.

## 3. Diagrams changed

`docs/architecture/c4/capabilities.puml`: the assistant asks for skills through `AssistantSkillProvider`.

## 4. Decisions

[ADR-0035](../adr/0035-skills-only-from-trusted-capabilities.md), and decisions 3 to 6 in the spec.

## 5. Evidence

[`docs/agent/tool-selection.md`](../agent/tool-selection.md): outage requests went from 10 to 16 right of 18, and everything
else stayed where it was (101 and 100 of 114). After rewording
the skill it is still 16 of 18, and 14 of 15 replies name the crew that covers the office, up from 3. `AssistantSkillsTest`, `ManifestValidatorTest`, and
`CapabilityContributionsApiTest` cover the choice, the rules, and a skill leaving with its capability.
`AssistantSkillNoticeTest` and `assistant.spec.ts`, in both hosts, cover the notice.

## 6. Not done and why

- **Some replies still make a free slot sound booked** (4 of 15), although the skill says not to. A small model does not
  follow every line.
- **An A2A peer is not told that a skill was given.** The notice is in the chat only.
- **The default model only.** A larger one may not need the skill, or may follow it better.
- **Skills from MCP servers,** with scripts, or written in the app are out of scope.

## 7. Next part's entry criteria

Met: on 2026-12-27 the owner asked for the rewording and the notice, and to merge if the results held, which they did.
