# 37. GSAP animates the landing page

## Status

Accepted. The owner asked for the page, and suggested GSAP, on 2026-12-27.

## Context and Problem Statement

The published site opened on a plain page of links. It should show what Armature does to someone who has never seen it,
and the owner suggested animating its capabilities with GSAP. The dependency policy did not list GSAP.

## Considered Options

- **GSAP**, with its ScrollTrigger and SplitText plugins
- **CSS animations only:** no dependency, but long sequences that pause, replay, and follow the scroll are hard to keep right
- **A recorded video:** heavy, goes stale, and cannot be read or tried

## Decision Outcome

GSAP, in `docs/site` only. The web hosts and packages do not use it.

- Each part of the page is written as the finished picture. The script sets the starting scene, so the page says the same
  without scripts, and stays still for people who ask their system for less motion.
- Claims come from the demo and its measurements, never invented for the page. The story does not: since December 27,
  2026 it is an online store, an example no industry owns, and the manifest shown is labelled as an example.

## Consequences

- GSAP has its own license, not an open source one: free to use, also commercially, but not in a tool that lets people
  build animations without code in competition with Webflow. The site is not such a tool; anything that would bring GSAP
  into the product needs a new decision.
- The landing page loads Roboto from Google Fonts, as the hosts do.
