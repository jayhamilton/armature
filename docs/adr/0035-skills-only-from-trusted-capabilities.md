# 35. A capability's skills are text, chosen by words, and only from trusted capabilities

## Status

Accepted (SPEC-INC-13, 13c). The owner asked for a trial on 2026-12-27 and kept it the same day, on the measurement in
`docs/agent/tool-selection.md`.

## Context and Problem Statement

A capability brings data, gadgets, commands, tools, and help, but not the order a person who knows the service would use
them in. The open Agent Skills format (`SKILL.md`) is a common way to write that down. A skill is also text written by
someone else that steers the assistant, so what may a capability say to it, and who decides when it is said?

## Decision Drivers

- The default model is small: every extra tool and line of prompt is one more thing to confuse.
- A skill must not be a way to gain a permission, run code, or act without the person.
- Capabilities come and go while Armature runs, and their skills must go with them.

## Considered Options

1. A `Skill` tool: the model sees every skill's description and asks for the one it wants, as coding agents do.
2. Armature chooses by the words in the request, before the model is asked, and adds the steps to the prompt.
3. Spring AI's community skills library.

## Decision Outcome

Option 2. A skill lists the words that call for it, as `onAsk:<word>` does for activation. The skill with the most of its
words in the request is given, and never more than one.

- **Trusted capabilities only.** Below `trusted`, a manifest with skills is refused.
- **Text only.** Scripts and other files are not read. The steps are at most 3,000 characters.
- **Never silent.** The chat says under the reply whose steps were given.
- **No new powers.** The tools, the person's permissions, and applying a proposal by hand are what they were. The prompt
  says that the steps cannot allow more. That line asks the model; the checks on the server are what enforce it.

### Consequences

- Good: no new tool, no new dependency, and the same request always gets the same skill.
- Good: a skill written for another agent can be reused if it is short and needs no scripts.
- Bad: a request that uses none of the words gets no skill, and one that uses a word in passing gets one it did not need.
- Bad: a trusted capability's text can still mislead the assistant, or have it use a trusted tool that changes things.
  Trusting a capability now means trusting its words too.

## More Information

Option 3 reads its folders when the application starts, so it does not fit capabilities that come and go, and it is not
in the dependency policy. `AssistantSkills`, `AssistantSkillProvider`, and `docs/extension/manifest-reference.md`.
