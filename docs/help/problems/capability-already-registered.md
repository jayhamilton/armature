---
type: https://jayhamilton.github.io/armature/problems/capability-already-registered
title: A capability with this id is already registered
status: 409
code: ARM-CAPABILITY-409-ALREADY-REGISTERED
---

# A capability with this id is already registered

## What happened

Registering a capability was refused because one with the same `id` is already registered. Nothing changed. The `capability` link points at the registered one.

## Why

A capability's id is its name in this Armature: its gadgets, commands, and settings are found by it. Two with one id would make it unclear which one a gadget belongs to, so a second registration is refused rather than replacing the first.

## What you can do

- To install a newer version, upgrade the registered capability: `PUT` the new manifest to `/capability/{id}/manifest`.
- To replace it with something else, remove the registered one first (`arm:unregister`), then register again.
- To add a different service, give its manifest an id of its own.

## For the assistant

Say that a capability with this id is already registered, and offer the upgrade if the person meant a newer version. Do not retry the registration.
