## Statistic

Displays a single metric with an optional icon, trend indicator, and caption — a lightweight alternative to the Number Card gadget.

### Configuration

- **Title / Subtitle** — shown in the card header.
- **Value** — the headline number or text (e.g. `1,204`, `98%`).
- **Label** — a short description under the value (e.g. "Active Users").
- **Change** — a signed value like `+2.4%` or `-3`; its sign drives the up/down trend arrow and color automatically. Non-numeric text (e.g. "n/a") shows as-is with no arrow. With live data, the change comes from the data, and is left out when the data has none.
- **Caption** — smaller supporting text below everything else.
- **Icon** — pick an icon shown alongside the value.
- **Theme** — the color of the whole gadget. *By its title*, the default, gives each title its own color, the same wherever the gadget is. *Success*, *Warning*, *Danger*, and *Info* keep their meaning whatever [theme](../tasks/choose-a-theme.md) the app is in: Success is always green, Warning orange, and Danger red.
- **Show the icon** — toggle whether the icon renders at all.
- **Transparent background** (under **Card**): takes away the card's fill and shadow, so the gadget sits on the page while the gadgets around it keep their cards. See [Configure a gadget](../tasks/configure-a-gadget.md#make-one-gadgets-background-transparent).

### Data Source

Choose a dataset to show live data instead of the values typed in. See [Connect a gadget to data](../tasks/connect-a-gadget-to-data.md).
