## App

Shows a service's own view, drawn by the service's MCP App: a capability brings it, and Armature shows it inside the
card in a sandbox, with the gadget's data.

### What the app may do

What the view may do is set by its capability's trust level, which a Capability Admin chooses:

- **Untrusted** (the default): the view only draws what it is given. It cannot reach the internet or ask the service
  for anything.
- **Limited**: the view may also ask its service for information, and reach the sites its capability allows.
- **Trusted**: the view may also ask its service to change things, if you may change this board, and open links on
  the sites its capability allows.

If the view asks for something its level does not allow, the card says so and nothing happens.

### Configuration

- **Title** — shown in the card header.
- **Transparent background** (under **Card**): takes away the card's fill and shadow, so the gadget sits on the page while the gadgets around it keep their cards. See [Configure a gadget](../tasks/configure-a-gadget.md#make-one-gadgets-background-transparent). The page shows through the service's view only when the view follows the app's light or dark theme, as the Status map's does; in a dark theme, a view that stays light is drawn on a light backing of its own, so its words stay readable.
