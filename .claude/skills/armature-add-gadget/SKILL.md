---
name: armature-add-gadget
description: Add a gadget type to Armature, either a contributed type on an existing element (a manifest entry, no code) or a new built in element in @armature/elements with its library.json entry, help page, and tests, drawn unchanged by the React and Angular hosts. Use when a board needs to show data in a way the library does not offer yet.
---

# Add a gadget

A gadget is drawn by a custom element from `@armature/elements` (ADR-0015), which every host renders unchanged;
the host only supplies the card and its header. So most new gadgets are not new code (SPEC-INC-06, decision 10).

## First, choose which kind

- **A contributed type** is an existing element with its own name, title, defaults, data source, and help, such
  as *Connection health* on the statistic element. Use it when a built in element can already draw the data.
  It is a few lines in a capability manifest: follow `armature-create-capability`, step 5.
- **A new element** is for a way of drawing nothing in `GADGET_ELEMENTS` offers (a map, a gauge, a timeline).
  The rest of this skill is about that.

## Steps for a new element

1. **Name it.** A `componentType` ending in `Component` (`GaugeComponent`), a tag `armature-<name>`
   (`armature-gauge`), and a help slug (`gauge`).
2. **Write the element** in `web/packages/elements/src/elements/<name>.ts`, extending the base in
   `gadget-element.ts` (Lit). It takes exactly two properties, `config` (property values by key) and `data`
   (the data source's value), and draws from them alone: no fetching, no host services, no global state.
   Put value shaping in `values.ts` as a pure function with a test in `values.test.ts`.
3. **Register it** in `GADGET_ELEMENTS` (`web/packages/elements/src/index.ts`) with a lazy `load`, so a host
   loads it only when a board shows one. Both hosts' registries pick it up from there; neither changes.
4. **Library entry.** Add it to `web/hosts/react/public/assets/api/library.json` and the Angular host's copy
   (and the `-prod` files): `componentType`, `title`, `subtitle`, `description`, `icon`, `tags`, `actions`,
   `semanticTypes`, and `propertyPages` whose properties each have a `schema` (the assistant fills them from
   it). The backend reads the React file as its built in library at build time, so contributed types can be
   based on it. Raise both counts in `GadgetLibraryTest` by one: the built in types, and those plus the one its
   contributed type test adds.
5. **Help page.** `docs/help/gadgets/<slug>.md`: what it shows, the data it expects (with an example value),
   and its properties. Both hosts copy these into their assets.
6. **Tests and checks.** `cd web/packages/elements && npm run build && npm test`; build both hosts; add a
   conformance step if the gadget does something a person interacts with. Run `GadgetLibraryTest`
   in the backend (`./mvnw -q test -Dtest=GadgetLibraryTest`), so the library still parses and the two hosts' copies
   agree.

## Done when

- The element draws from `config` and `data` only, and its value shaping has tests.
- The library entry's properties all have a schema, and the help page exists.
- Both hosts build with no change of their own, and a capability can name the new type as a `@baseType`.
