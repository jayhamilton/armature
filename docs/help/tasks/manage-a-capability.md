---
title: Manage a capability
description: Activate, retry, disable, enable, configure, or remove a registered capability.
topic: task
---

# Manage a capability

You need the Capability Admin role. Everyone signed in can see the list.

## Steps

1. Select **Settings** at the top of the screen and open the **Capabilities** tab.
2. Find the capability under **Registered capabilities**. Its **State** shows why it failed, if it did.

   [![The Capabilities tab, with the state and the actions of each registered capability](../images/capabilities.png)](../images/capabilities.png)

3. Under **Actions**, select what you need. Only the actions its state allows are shown:

| Action | Does |
| --- | --- |
| **Activate** | Starts an INACTIVE capability now, instead of on first use |
| **Retry** | Tries a FAILED activation again, after the service is back |
| **Disable** | Takes everything it adds off every screen; placed gadgets stay and show no data |
| **Enable** | Brings a DISABLED capability back to INACTIVE |
| **Settings** | Opens its settings, such as a default ticket severity; **Save** sends what you changed |
| **Remove** | Removes it and everything it adds, after you confirm. Disable an active capability first |

A line under the table confirms each change, for example *Hosting is ACTIVE.*

## Related topics

- [Capabilities](../concepts/capabilities.md)
- [Register a capability](register-a-capability.md)
