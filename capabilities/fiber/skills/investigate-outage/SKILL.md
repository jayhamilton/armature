---
name: investigate-outage
description: Finds out what is wrong when the office connection is down and when it can be repaired. Use when someone reports an outage or asks why the internet or network is down.
---

1. Read the data view `fiber-connection` with answer_with_gadget. If it is not Down, say the line is up and stop.
2. Call outage_map_list_outages for the cause and the area. If that tool is not offered, leave the cause out.
3. Read the data view `crew-availability` with answer_with_gadget. Pick the crew whose area is the outage's area, even when
   another crew is free sooner.
4. Reply in three or four short sentences: the state of the line, the cause, and that crew with its next free slot. If a
   crew from another area is free sooner, name it as another option and say which area it covers. No visit is booked, so
   say "next free slot", never "scheduled", "assigned", or "arriving". Say that a repair ticket can be opened from the
   Commands menu of a Connection health gadget. You cannot open one.

Do not propose a board unless the person asks for one.
