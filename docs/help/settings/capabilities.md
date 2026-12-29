## Capabilities tab

A capability is a service that adds to Armature without a release: gadget types, commands, data, and optionally an
assistant skill. Everyone signed in sees the list; registering and managing them needs the Capability Admin role.

### Register a capability

Paste the service's manifest (a JSON file its team gives you) into **Manifest** and select **Register**. If it is
refused, the tab lists every problem in the manifest and where it is.

### Registered capabilities

Each row shows the capability, what it **Adds**, and its **State**. Under **Actions**, only what its state allows is
shown:

- **Activate**: starts an INACTIVE capability now, instead of on first use.
- **Retry**: tries a FAILED activation again.
- **Disable**: takes everything it adds off every screen. **Enable** brings it back.
- **Settings**: opens its settings; **Save** sends what you changed.
- **Remove**: removes it and everything it adds, after you confirm. Disable an active capability first.

### Related topics

- [Capabilities](../concepts/capabilities.md)
- [Register a capability](../tasks/register-a-capability.md)
- [Manage a capability](../tasks/manage-a-capability.md)
- [Assistant skills](../concepts/assistant-skills.md)
