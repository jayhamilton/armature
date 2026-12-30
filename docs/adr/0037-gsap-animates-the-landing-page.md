# 37. GSAP animates the landing page

## Status

Accepted. The owner asked for the page, and suggested GSAP, on 2026-12-27. Amended by ADR-0039: the hosts use GSAP too, and
already did when this was written. Amended on 2026-12-30: the hero may show
examples that are not in the demo, when it says so.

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
- Claims come from the demo and its measurements, never invented for the page. Since December 27, 2026 the demo and the
  page tell the same story, an online store: an example no industry owns. The manifest shown is the demo's, shortened.
- Since December 30, 2026 the hero answers three people's questions on one board: the demo's store owner, a developer, and a
  volunteer coordinator. Four portals becoming four gadgets suggested that Armature only combines portals; that scene now
  opens the measured comparison, which is about portals. The coordinator's question is in the demo too, through the
  Volunteers capability (SPEC-INC-19). The developer's is not, and the hero says so while it shows. Numbers about Armature itself still come only from the measurements.

## Consequences

- GSAP has its own license, not an open source one: free to use, also commercially, but not in a tool that lets people
  build animations without code in competition with Webflow. The site is not such a tool; anything that would bring GSAP
  into the product needs a new decision.
- The landing page loads Roboto from Google Fonts, as the hosts do.
