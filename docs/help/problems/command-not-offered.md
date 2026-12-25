---
type: https://jayhamilton.github.io/armature/problems/command-not-offered
title: This command is not offered here now
status: 409
code: ARM-COMMAND-409-NOT-OFFERED
---

# This command is not offered here now

## What happened

Running a command on a gadget was refused because the gadget does not offer that command now. Nothing was sent to any service. The `detail` names the gadget and the command.

## Why

A capability offers a command on a gadget only while the gadget's data calls for it, for example *Open a repair ticket* only while a connection is down. The data may have changed since the menu was shown, or the capability that contributes the command may have been disabled.

## What you can do

- Reload the gadget: its menu shows the commands it offers now, from its `arm:command` links.
- If the command should be there, check that its capability is enabled (ask a Capability Admin).

## For the assistant

Say that the command is not offered now and why that usually happens, from the `detail`. Do not retry; read the gadget's data again and offer only the `arm:command` links it has.
