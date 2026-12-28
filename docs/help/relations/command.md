---
title: "arm:command"
description: "Run a command a capability contributes to this gadget, offered while the gadget's data calls for it."
---

# arm:command

Run a command a capability contributes to a gadget, such as the Hosting capability's *Open a support ticket*.
A gadget's data (`GET /gadgetInstance/{id}/data`) carries one `arm:command` link per command it offers now:
the link's `name` is the command (`hosting.openTicket`) and its `title` what a menu shows.

| | |
| --- | --- |
| Method | `POST` |
| Address | `/gadgetInstance/{id}/command/{command}` (the link's `href`) |
| Request | No body. Armature fills the command's request from the gadget, its data, and the capability's settings. |
| Answer | `CommandResult`: the command, the service's status, and the resource it made or changed. |
| Offered when | A live capability places the command on the gadget's header, its `when` clause holds for the gadget and its data now, and you may change the board (`board:edit`). |
