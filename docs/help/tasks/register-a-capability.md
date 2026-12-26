---
title: Register a capability
description: Add a service to Armature by registering its manifest.
topic: task
---

# Register a capability

You need the Capability Admin role. The service's team gives you its manifest (a JSON file); writing one is covered
in the developer guide.

## Steps

1. Select **Settings** at the top of the screen and open the **Capabilities** tab.
2. Paste the manifest into **Manifest**.
3. Select **Register**.

The capability appears under **Registered capabilities**, INACTIVE, with what it **Adds** (for example *1 gadget
type, 1 command*). It is activated the first time something needs it, or select **Activate** to start it now.

## If it is refused

The dialog lists every problem in the manifest with where it is, for example
[The capability manifest is not valid](../problems/capability-manifest-invalid.md) or
[A capability with this id is already registered](../problems/capability-already-registered.md). Fix the manifest and
register again. To change a registered capability, its team upgrades it through the API.

## Related topics

- [Capabilities](../concepts/capabilities.md)
- [Manage a capability](manage-a-capability.md)
