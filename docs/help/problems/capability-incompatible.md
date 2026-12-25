---
type: https://jayhamilton.github.io/armature/problems/capability-incompatible
title: The capability needs another version of Armature
status: 422
code: ARM-CAPABILITY-422-INCOMPATIBLE
---

# The capability needs another version of Armature

## What happened

Registering or upgrading a capability was refused because its manifest's `engines.armature` range does not include this Armature's contract version. Nothing was registered or changed. The `detail` names both.

## Why

A capability says which versions of Armature's contract it was written for. Loading it into another one could leave its gadgets, menus, or commands half working, so Armature refuses it whole instead.

## What you can do

- Use a version of the capability made for this Armature, if its publisher has one.
- If the capability does work with this version, its publisher can widen `engines.armature` (for example to `^1.0.0`) and publish it again.
- An administrator can see this Armature's contract version in the `detail`.

## For the assistant

Say which range the capability asks for and which version this Armature is, from the `detail`. Do not retry, and do not suggest editing the range unless the person publishes the capability.
