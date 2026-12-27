---
type: https://jayhamilton.github.io/armature/problems/data-source-invalid
title: The gadget's data source cannot be used
status: 422
code: ARM-DATA-422-SOURCE-INVALID
---

# The gadget's data source cannot be used

## What happened

Armature could not read this gadget's data because its data source, as configured, cannot be used. Nothing was fetched. The `errors` entry points at the part of the gadget's `properties.dataSource` that is wrong, and the `detail` says why.

## Why

A gadget's data source names a kind of source by `@type` (for example `RestSource`) and the settings that kind needs. The usual causes are:

- an `@type` that no data source in this Armature has;
- a dataset, or the endpoint it reads, that was deleted, or that is another organization's;
- an endpoint address on a host nobody approved for your organization, or on one that is not on the public internet, which keeps a board from being used to reach internal systems;
- a `select` or `map` entry that is not a JSON Pointer.

## What you can do

- Open the gadget (the `gadgetInstance` link) and choose its data source again.
- If the endpoint is right but its host is refused, ask your organization's administrator to approve it under Settings, Endpoints. A host inside a private network can only be allowed by whoever runs Armature (`armature.datasource.allowed-hosts`).

## For the assistant

Say which part of the data source is wrong, in plain words, using the `errors` pointer. Offer to change the gadget's data source through its `arm:configure` link. Never suggest a different address to get around the approved hosts.
