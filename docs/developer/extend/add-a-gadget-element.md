---
title: Add a gadget element
description: Add a new way of drawing data as a custom element every host renders unchanged.
topic: task
---

# Add a gadget element

Most new gadgets are not new code: a contributed gadget type in a manifest reuses an existing element with its own
name, defaults, and data. Write an element only for a way of drawing that no element offers.

## Steps

1. **Name it:** a `componentType` ending in `Component` (`GaugeComponent`), a tag `armature-<name>`, a help slug.
2. **Write the element** in `web/packages/elements/src/elements/<name>.ts`, extending the base in
   `gadget-element.ts`. It takes exactly `config` and `data` and draws from them alone: no fetching, no host
   services. Put value shaping in a pure function with a test.
3. **Register it** in `GADGET_ELEMENTS` (`web/packages/elements/src/index.ts`) with a lazy `load`. Both hosts pick it
   up from there.
4. **Add the library entry** to `web/hosts/react/public/assets/api/library.json` and the Angular host's copy, with
   property pages whose properties each have a `schema` (the assistant fills them from it). Then raise both counts in
   `GadgetLibraryTest` by one: the built in types, and those plus the one its contributed type test adds.
5. **Write its help page** in `docs/help/gadgets/<slug>.md`: what it shows, the data it expects with an example,
   its properties. It appears in the help panel and in the user guide.
6. **Check:** `cd web/packages/elements && npm run build && npm test`, build both hosts, and run
   `./mvnw -q test -Dtest='GadgetLibrary*'` in `backend`.

## Result

Both hosts draw the new gadget with no change of their own, and a capability can name it as a `@baseType`.

## Related topics

- [Web hosts and sync](../architecture/web-hosts-and-sync.md)
- [ADR-0015: the custom element gadget contract](https://github.com/jayhamilton/armature/blob/main/docs/adr/0015-custom-element-gadget-contract.md)
