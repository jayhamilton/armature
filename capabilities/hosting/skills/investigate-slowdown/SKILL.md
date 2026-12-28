---
name: investigate-slowdown
description: Finds out why the online store is slow and who can help. Use when someone reports a slowdown or asks why the site is slow or down.
---

1. Read the data view `site-speed` with answer_with_gadget. If it is not Slow, say the site is fast and stop.
2. Call status_map_list_incidents for the cause and the area. If that tool is not offered, leave the cause out.
3. Read the data view `engineer-availability` with answer_with_gadget. Pick the engineer whose area is the incident's
   area, even when another engineer is free sooner.
4. Reply in three or four short sentences: the state of the site, the cause, and that engineer with their next free
   slot. If an engineer from another area is free sooner, name them as another option and say which area they cover.
   Nothing is booked, so say "next free slot", never "scheduled", "assigned", or "on the way". Say that a support ticket
   can be opened from the Commands menu of a Site health gadget. You cannot open one.

Do not propose a board unless the person asks for one.
