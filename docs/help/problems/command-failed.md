---
type: https://jayhamilton.github.io/armature/problems/command-failed
title: The service did not carry out the command
status: 502
code: ARM-COMMAND-502-FAILED
---

# The service did not carry out the command

## What happened

A capability's command was sent to its service, and the service refused it or could not be reached. The `detail` names the command and says what the service answered, when it answered. Armature changed nothing itself.

## Why

A command is carried out by the service that contributes it, not by Armature. Armature fills in the request and sends it, and passes on what the service says when it refuses.

## What you can do

- Try again later if the service did not answer.
- If it refused, read the service's reason in the `detail`; a Capability Admin can check the capability's settings, which may fill part of the request.
- Ask the service's owner if it keeps refusing.

## For the assistant

Say which command failed and what the service said, from the `detail`. Do not retry more than once, and never change the capability's settings yourself.
