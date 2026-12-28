---
type: https://jayhamilton.github.io/armature/problems/capability-manifest-invalid
title: The capability manifest is not valid
status: 422
code: ARM-CAPABILITY-422-MANIFEST-INVALID
---

# The capability manifest is not valid

## What happened

Registering or upgrading a capability was refused because its manifest breaks one or more of the manifest's rules. Nothing was registered or changed. `errors` lists every rule broken, each with a JSON Pointer to the member at fault.

## Why

Armature checks a whole manifest before it stores anything, so a capability is never half loaded: a menu item that names a command nobody declared, or a `when` clause with a typo, would otherwise sit unnoticed and never show. Unknown members are refused too, so a misspelled member is found now rather than silently ignored.

## What you can do

- Fix each member `errors` points at. The rules are in `contracts/capabilities/capability-manifest.v1.schema.json` and the manifest reference in the extension guide.
- A help page in a registered manifest must carry its `markdown`; a `path` works only for manifests read from a capability folder.
- Command ids are `<capability id>.<name>`, such as `hosting.openTicket`.
- Send the corrected manifest again.

## For the assistant

List the members `errors` points at and what each detail says, in plain words. Do not guess a fixed manifest for the person unless they ask; never retry the registration yourself.
