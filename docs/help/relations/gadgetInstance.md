---
title: "arm:gadgetInstance"
description: "The gadget a pinned answer became."
---

# arm:gadgetInstance

The gadget instance a pinned answer became. It reads its own data through `arm:data`, like any gadget,
so it shows the current value whether or not you look at the pinned answer.

| | |
| --- | --- |
| Method | `GET` |
| Address | `/gadgetInstance/{id}` (the link's `href`) |
| Offered when | The gadget is still on its board and you may read the board. Removing the gadget unpins the answer. |
