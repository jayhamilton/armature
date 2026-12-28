---
title: Glossary
description: The words this guide uses, in one place.
topic: concept
---

# Glossary

**Answer.** What the assistant found for a question, shown as a gadget in an Answer card, ready to pin.

**Board.** A page of gadgets in rows and columns, with a state: Draft, Published, Locked, or Archived.

**Board composition.** A board the assistant proposes, new or as changes to an existing one, that you apply, reject,
or undo.

**Capability.** Armature's plugin: a service described by one manifest; registering it adds its data, gadget types,
commands, settings, help, apps, and, optionally, assistant skills to Armature. It works fully without a skill.

**Channel.** A way Armature reaches you outside the app: email, SMS, Teams, Slack, or in the app itself.

**Command.** An action a capability offers on a gadget, such as opening a support ticket.

**Dataset.** Something a service answers, chosen and named by a person, such as *Open tickets by status*. Gadgets show it,
and the assistant answers from it.

**Data source.** Where a gadget's data comes from: manual values, a dataset, or a capability's data view.

**Digest.** A scheduled summary of a board, sent on the channels you choose.

**Endpoint.** An HTTP address that answers JSON, connected once by an administrator, from which people make datasets.

**Gadget.** One card on a board: a chart, number, table, text, video, illustration, or app.

**Link.** An action a resource offers you now. Armature shows a button only when its link is there; see Link
relations in this guide.

**Organization.** The group your account belongs to. Boards are never visible across organizations.

**Pinned answer.** An answer placed on a board as a gadget, kept current by Armature.

**Problem.** Armature's answer when something cannot be done, with a help page that says why and what to do.

**Role.** Viewer, Editor, or Owner on a board; Org Admin or Support Agent in an organization; Capability Admin on the
platform. See [Roles and permissions](roles-and-permissions.md).

**Row.** A band across a board, with its own columns and, if you like, its own width. See
[Change a board's layout](../tasks/change-a-board-layout.md).

**Skill.** In this guide, an assistant skill: optional steps a trusted capability gives the assistant for a kind of
request, in the open Agent Skills format (`SKILL.md`). It is always part of a capability and adds no tool and no
permission. See [Assistant skills](assistant-skills.md). The Claude Code skills in Armature's source code are something
else: they help a coding assistant build a capability and never run in Armature.

**Sync.** Sending the changes kept in your browser to the server, and reading the server's newer versions.
