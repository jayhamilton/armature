---
title: Assistant skills
description: The optional steps a capability can give the assistant for its kind of request, and what a skill can and cannot do.
topic: concept
---

# Assistant skills

An **assistant skill** is know how that a service can bring for the assistant: the steps a person who knows that service
would take for a certain kind of request, written down once by the service's team.

A skill is always part of a [capability](capabilities.md), and it is optional. The capability adds what you see, such as
data, gadgets, commands, and help, and the assistant can already answer from all of it. A skill only adds how the
assistant should use them, such as what to read first and what to say. Of the demo's seven capabilities, only
Hosting has one.

Skills are written in the open Agent Skills format, a `SKILL.md` file, so a skill written for another agent can often
be reused as it is.

:::note Not the same as Claude Code skills

Armature's source code also has skills, in its `.claude/skills` folder. Those help a coding assistant such as Claude
Code build a capability, and Armature never reads them. This page is only about skills the assistant is given while you
use Armature.

:::

## How a skill reaches the assistant

| | What happens |
| --- | --- |
| Who adds it | A capability, as part of its manifest. Only a capability an administrator trusts fully may bring skills. |
| When it is given | When your request has one of the words the skill lists, such as *slow* or *slowdown*. If several skills match, only the one with the most of its words in your request is given, so two services' steps never mix. |
| Who gets it | Anyone signed in who asks the assistant. |
| How you know | A line under the reply says so, for example *The assistant was given steps by Hosting for this answer (investigate-slowdown).* It says given, not followed, because the assistant may not follow every step. |
| How long it lasts | While its capability is registered and not disabled or failed. Disabling or removing the capability takes its skills away with it. |

The Capabilities tab lists a capability's skills with everything else it **Adds**, for example *1 assistant skill*.

## What a skill cannot do

A skill is words, not a key. It adds no tool and no permission: the assistant still acts as you, sees only the data you
may read, and proposes boards you apply yourself. Your own words win over a skill's steps. Scripts and other files that
come with a skill are never read or run.

## Try it in the demo

The demo's Hosting capability brings the skill *investigate-slowdown*. Sign in, open the assistant, and ask *Why is the
site slow?* The steps have the assistant read the site's speed first and, while the site is slow, the incident behind it
and the support engineer who covers that area. The line under its reply names the skill.

## Related topics

- [Capabilities](capabilities.md)
- [The assistant](the-assistant.md)
- [Ask the assistant](../tasks/ask-the-assistant.md)
- [Register a capability](../tasks/register-a-capability.md)
