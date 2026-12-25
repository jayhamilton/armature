---
type: https://jayhamilton.github.io/armature/problems/capability-unavailable
title: The capability behind this is not available
status: 503
code: ARM-CAPABILITY-503-UNAVAILABLE
---

# The capability behind this is not available

## What happened

Armature did not read this gadget's data, or run this command, because it comes from a capability that contributes nothing right now. The `detail` says which capability and why: an administrator disabled it, it could not be activated (for example, its service did not answer), or it was removed. Nothing on your board was changed or deleted.

## Why

A capability brings gadget types, data sources, commands, and help to Armature. When it is switched off or not working, what it brought stops being offered, but gadgets already on boards stay where they are, so nobody's board loses its layout because of an administrator's switch.

## What you can do

- Wait and reload: when the capability is enabled again, or its service answers again, the gadget shows its data by itself.
- Ask a Capability Admin about the capability named in the `detail`; the `capability` link, when present, shows its state and why its last activation failed.
- If you no longer need the gadget, remove it from the board.

## For the assistant

Say which capability is unavailable and why, from the `detail`, and that the gadget stays on the board. Do not retry; suggest asking a Capability Admin, who can enable or retry the capability.
