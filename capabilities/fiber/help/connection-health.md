# Connection health

The **Connection health** gadget shows whether the main office fiber line is working now: **Good** when it
is, **Down** during an outage. It reads the Fiber service's inventory (TMF638) and changes by itself when
the service reports a change, so you do not need to reload the board.

## What you can do

- Ask the assistant *"Is my fiber up?"* to get the same answer with the latest value.
- When the line is down, check the **5G data usage** and **Device status** gadgets: the routers fail over to
  the 5G line, which shows as a spike in data used.

The gadget comes from the **Fiber** capability. If an administrator disables it, the gadget stays on your
board and says that its capability is not available.

## Opening a repair ticket

While the line is **Down**, the gadget's menu offers **Open a repair ticket**, if you may change the board. It
opens a ticket with the Fiber service (TMF621) saying which line is down, with the severity a Capability Admin
set in the Fiber capability's settings (major unless changed). The menu item is not offered while the line is
good.
