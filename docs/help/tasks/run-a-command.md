---
title: Run a command on a gadget
description: Use an action a capability offers on a gadget, such as opening a repair ticket.
topic: task
---

# Run a command on a gadget

A capability can offer commands on its gadgets when they apply. For example, the Fiber service offers **Open a repair
ticket** on *Connection health* while the connection is down.

## Steps

1. Select **Commands** in the gadget's header. The button is there only when the gadget offers a command now.
2. Choose the command.

   [![The Connection health gadget says the fiber is down, and its Commands menu offers Open a repair ticket](../images/run-a-command.png)](../images/run-a-command.png)

A line under the header says how it went: *Open a repair ticket: done* with the new item's id, or that it did not work
and why.

You need to be able to change the board (Editor, Owner, or Org Admin).

## Related topics

- [Capabilities](../concepts/capabilities.md)
- [The service did not carry out the command](../problems/command-failed.md)
