# SPEC-INC-19: A capability for a volunteer coordinator

Status: **asked for by the owner on 2026-12-30**, after the landing page began to show three people's questions on one
board, two of them with data the demo did not have.

## Goal and vision outcome

**No assumptions.** The demo so far is one online store. A second story, for someone with a different job, shows that the
board, the gadgets, and the assistant are not made for that store: a coordinator asks *Are we covered for Saturday's food
drive?* and gets an answer from the same installation. It also gives the owner something to show a nonprofit.

## Scope (19a)

- A mock service under `/demo/volunteers`: a food drive, its shifts, and drivers who are free.
- `capabilities/volunteers`: a manifest with an endpoint, three data sources, three gadget types, and their help.
- The landing page says the coordinator's question is in the demo, and *Explore the demo* has steps for it.

## Out of scope

- Commands (such as asking a driver), events, a skill, and settings.
- A board made in advance, and a demo user or organization of its own.
- The landing page's developer question, which stays an illustration.

## Files and modules touched

`capabilities/volunteers`; the backend's `demo` module (`VolunteerService`, `VolunteerData`); `docs/site/src/landing`; docs.

## Tests

`VolunteersCapabilityTest` (the three data views as answers, the three gadget types with their data and help) and
`DemoServicesTest` (every item reads by its href).

## Decisions taken

1. **Only built in gadgets.** A statistic and two tables, so the capability stays a manifest with no host code. The landing
   page draws the shifts as dots; Armature shows them as a table.
2. **The drive's totals are counted from its shifts,** so the two cannot disagree.
3. **`DemoScenario` does not move it.** The scenario is the store's story; the food drive stays as it is and is read by polling.
4. **Nobody is contacted.** The drivers are first names with made up data, and the help says that Armature contacts nobody.
