# 39. GSAP moves the hosts

## Status

Accepted. The owner allowed GSAP in the apps on 2026-12-27. Amends ADR-0037.

## Context and Problem Statement

ADR-0037 and the dependency policy said GSAP is for `docs/site` only and that the hosts do not use it. That was wrong: both
hosts already depended on it, for fades when a board or a gadget appears. The owner has since asked for a new look with
better motion and interaction, made with GSAP, and has said it must not look like the GSAP site.

## Considered Options

- **GSAP in both hosts,** with its Flip and SplitText plugins
- **The browser's own animations only:** enough for a hover or a sliding line, but a layout change that moves every gadget
  from where it is to where it goes, and can be interrupted halfway, would be written by hand
- **One animation library per framework** (Motion for React, Angular's own): two looks to keep the same

## Decision Outcome

GSAP, in the hosts and `docs/site`. The shared packages do not use it, so a host that brings no GSAP can still draw every gadget.

- **Motion explains a change** (where a gadget went, which value is new) or it is left out. It lasts under half a second,
  except for a chart drawing itself when its board opens.
- **What CSS does well stays CSS:** colors, hovers, and the line under the open board's tab.
- **People who ask their system for less motion see the result at once.**

## Consequences

- GSAP has its own license, not an open source one: free to use, also commercially, but not in a tool that lets people build
  animations without code in competition with Webflow. Armature's boards are not such a tool. A gadget or setting that let
  people author animations would need this looked at again.
- Both hosts carry GSAP's weight, as they already did.
