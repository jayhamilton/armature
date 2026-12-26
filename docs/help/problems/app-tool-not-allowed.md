---
type: https://jayhamilton.github.io/armature/problems/app-tool-not-allowed
title: The app may not call this tool
status: 403
code: ARM-APP-403-TOOL-NOT-ALLOWED
---

# The app may not call this tool

## What happened

A gadget drawn by a service's own MCP App asked Armature to call one of the service's tools, and Armature refused. The `detail` says why: the capability's trust level lets its apps call no tools, or only tools that read; the tool belongs to another server; the capability's tools filter leaves it out; or the tool changes things and you may not change this board.

## Why

An MCP App is the service's own code running inside your board. Armature keeps it in a sandbox, and the capability's `trust` level, chosen by the administrator who registered it, says how far it may reach: an `untrusted` app may only draw what it was given, a `limited` one may also call its own server's tools that only read, and a `trusted` one may also call tools that change things, for people who may change the board.

## What you can do

- Nothing is wrong with your board: the gadget still shows what it was given.
- If the app should be able to do this, ask a Capability Admin to look at the capability's trust level and its tools filter (Configuration, Capabilities).
- If the tool changes things, ask the board's owner for edit access.

## For the assistant

Say that the app's request was refused and why, from the `detail`, and that the board is unchanged. Suggest asking a Capability Admin about the capability's trust level if the person needs the app to do more.
