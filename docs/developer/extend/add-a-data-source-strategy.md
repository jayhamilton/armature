---
title: Add a data source strategy
description: Teach Armature a new way of reaching data with one class found by its type.
topic: task
---

# Add a data source strategy

A gadget names its data source by `@type`, and the backend reads it through `GET /gadgetInstance/{id}/data`. A new
kind of source is one new class. Data behind an HTTP API that answers JSON is already a `RestSource`; write a
strategy only for a new way of reaching data.

## Steps

1. **Name the `@type`**, ending in `Source`, and decide the members it reads besides the shared ones (`@type`,
   `updateMode`, `pollSeconds`, `select`, `map`).
2. **Write a `@Component` implementing `DataSourceStrategy`** in the `datasource` module. Return the raw answer;
   throw `DataSourceInvalidException(reason, pointer)` for a configuration you cannot use, and
   `DataSourceUnavailableException(reason)` when the source does not answer. Never refer to another strategy.
3. **Keep the network rule:** nothing leaves the process to an address that is not on
   `armature.datasource.allowed-hosts`, and no redirects are followed. A source that reads through something an
   organization owns also checks that it is this organization's, in `resolve`, as `RestSource` does.
4. **Mark it** `@DesignPattern(pattern = Pattern.STRATEGY_REGISTRY, role = "ConcreteStrategy", ...)` and regenerate the
   pattern catalog: `./mvnw -q test -Dtest=PatternCatalogTest -Dpatterns.write=true`.
5. **Test it** like `GadgetDataApiTest`: place a gadget with your source, follow its `arm:data` link, check the
   value, with a fake standing in for the outside system.

## Result

Gadgets and capabilities can name the new `@type`; no gadget, host, registry, or other strategy changed.

## Related topics

- [Ways to extend Armature](ways-to-extend.md)
- [The Strategy and Registry pattern](https://github.com/jayhamilton/armature/blob/main/docs/patterns/strategy-registry.md)
