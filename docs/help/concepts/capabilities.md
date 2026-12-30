---
title: Capabilities
description: How a service joins Armature through one manifest, and what it can add.
topic: concept
---

# Capabilities

A **capability** is Armature's plugin: a service described by one manifest. When an administrator registers it,
everything it offers appears in every Armature screen, with no new portal and no change to Armature:

| A capability can add | Where you see it |
| --- | --- |
| Data views | Gadgets and the assistant's answers read them |
| Gadget types | The gadget library, for example *Site health* |
| Commands | A gadget's **Commands** button, for example *Open a support ticket* when a site is slow |
| Settings | The capability's **Settings** on the Capabilities tab, for example a ticket's default severity |
| Help | The gadget's help panel and this guide's assistant |
| An app | An App gadget the service draws itself, in a sandbox |
| Assistant skills (optional) | The assistant, for requests that call for them; a line under the reply says so. Only from a capability trusted fully; a capability works without them. See [Assistant skills](assistant-skills.md) |

[![The Capabilities tab: each registered capability with its state, what it adds, and its actions](../images/capabilities.png)](../images/capabilities.png)

## States

A capability is activated when it is first needed. The Capabilities tab shows its state:

| State | Means |
| --- | --- |
| DISCOVERED, VALIDATED | Passing steps while the manifest is read and checked during registration |
| INACTIVE | Registered and ready; activated on first use |
| ACTIVATING | Being activated |
| ACTIVE | In use; its contributions are on screen |
| FAILED | Activation did not work; the reason is shown, and it can be retried |
| DISABLED | Switched off by an administrator; its contributions are gone |

Gadgets already placed from a disabled or removed capability stay on their boards and show no data until it is back
([The capability behind this is not available](../problems/capability-unavailable.md)).

## Ask the assistant what is installed

Ask *What capabilities are configured?* or *Which tools does the Status map give you?*, and the assistant reads the list the
Capabilities tab shows: each one's state, what it adds, its skills, and which of its tools it is offered and why
not. It only reads. Activating, disabling, or changing a capability stays with an administrator.

## Who manages them

Registering, activating, disabling, enabling, changing settings, and removing capabilities need the Capability Admin
role. Everyone signed in sees what capabilities add. Writing a manifest is covered in the developer guide.

## Related topics

- [Assistant skills](assistant-skills.md)
- [Register a capability](../tasks/register-a-capability.md)
- [Manage a capability](../tasks/manage-a-capability.md)
- [Run a command on a gadget](../tasks/run-a-command.md)
