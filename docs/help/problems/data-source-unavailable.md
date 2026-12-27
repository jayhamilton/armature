---
type: https://jayhamilton.github.io/armature/problems/data-source-unavailable
title: The data source did not answer
status: 502
code: ARM-DATA-502-SOURCE-UNAVAILABLE
---

# The data source did not answer

## What happened

Armature asked the gadget's data source for its data, and the source did not give a usable answer: it was unreachable, took longer than 10 seconds, answered with an error, or answered with something other than JSON. The `detail` says which.

## Why

The data comes from another system, read by Armature's server on your behalf. That system may be down, slow, or refusing the request (for example because its credential expired).

## What you can do

- Try again with the `retry` link; many of these problems pass on their own.
- If it keeps happening, check the endpoint under Configuration, Endpoints: its address, and its credential if it needs one. For a dataset, check its path too, under Configuration, Datasets.
- If the source is another agent (a capability's peer agent over A2A), the `detail` names it; its card must answer at the address the capability's manifest gives, and the agent must finish its task within 15 seconds. A capability whose agent's card does not answer stays `FAILED` until it is retried.
- The rest of the board keeps working; only this gadget waits for its data.

## For the assistant

Say that the gadget's data source did not answer and that the board is otherwise fine. Offer to try again through the `retry` link once. Do not retry in a loop.
