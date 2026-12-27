# Strategy with registry

Consolidation without a new monolith depends on one move: supporting a new gadget, data source,
or channel adds a class and a registration, never an edit to code that already works. This
pattern is that move, and every extension seam in the plan uses it.

## Intent

Define a family of interchangeable behaviors, and select one at runtime by looking it up by name
(here, by `@type`) instead of branching on the name.

## The problem in Armature

The Angular host once chose a gadget component with a `switch` on `componentType`, so every new
gadget edited that `switch`. It now uses a lookup table
([`gadget-registry.ts`](../../web/hosts/angular/src/app/gadgets/gadget-registry.ts)), but that
table is Angular specific, and data sources, channel renderers, and gadget representations will
need the same thing in every host and in the backend.

## Participants

| Role | In Armature | Responsibility |
| --- | --- | --- |
| Registry | [`TypeRegistry`](../../web/packages/core/src/type-registry.ts) | Maps each `@type` to its strategy; refuses duplicates; reports unknown types clearly |
| Strategy | The registered value, for example a gadget element loader or a data source | One behavior for one `@type` |
| Client | The code that asks the registry, for example a gadget host | Calls `resolve(type)` and uses the strategy without knowing which one it is |

## Second example: assistant ui parts (INC-00e)

The assistant's reply carries ui parts, each with a `componentType` (`gadget-suggestion`,
`gadget-move`, `row-layout`, and four more). The Angular panel used to decide what to do with a
part in a seven branch `if` chain, and every new tool meant editing it. Now
[`ui-part-resolvers.ts`](../../web/packages/core/src/agent/ui-part-resolvers.ts) in
`@armature/core` registers one resolver per `componentType` in a `TypeRegistry`, and both hosts
call `resolveUiPart(part, actions)`:

| Role | In the assistant |
| --- | --- |
| Registry | The `TypeRegistry<UiPartResolver>` built by `createUiPartResolvers()` |
| Strategy | `resolveGadgetSuggestion`, `resolveGadgetMove`, `resolveRowLayout`, and the rest; each looks up what the part refers to and applies it |
| Client | Each host's panel, through `resolveUiPart`, which never branches on `componentType` |

The resolvers reach the board through `AgentActions`, a port each host implements with its own
services, so the same resolver changes a React board and an Angular board. The React host uses a
second registry, [`partCardRegistry.ts`](../../web/hosts/react/src/app/agent/partCardRegistry.ts),
to choose the card that shows each part, so adding a part type is one resolver in core and one
card per host, with no existing code edited.

## Third example: PATCH media types (INC-01a, backend)

Every TMF 630 resource accepts `PATCH` in two formats, chosen by `Content-Type`. Instead of an
`if` on the media type in each controller, each format is a strategy registered by its media type:

| Role | In the backend |
| --- | --- |
| Registry | [`PatchStrategies`](../../backend/src/main/java/com/addf/backend/armature/tmf/PatchStrategies.java), built by Spring from every `PatchStrategy` bean |
| Strategy | [`PatchStrategy`](../../backend/src/main/java/com/addf/backend/armature/tmf/PatchStrategy.java) |
| ConcreteStrategy | [`MergePatch`](../../backend/src/main/java/com/addf/backend/armature/tmf/MergePatch.java) (RFC 7386), [`JsonPatch`](../../backend/src/main/java/com/addf/backend/armature/tmf/JsonPatch.java) (RFC 6902) |
| Client | The board, row, and gadget instance controllers |

Tests: [`PatchTest`](../../backend/src/test/java/com/addf/backend/armature/tmf/PatchTest.java)
checks both formats against their RFCs' examples.

## Fourth example: data sources (INC-04, backend)

A gadget names its data source by `@type` in `properties.dataSource`, and the server reads it. The
plan's measure for this seam is that `RestSource` was added without touching `StaticJsonSource` or
anything that uses data sources;
[`DataSourceOpenClosedTest`](../../backend/src/test/java/com/addf/backend/armature/datasource/DataSourceOpenClosedTest.java)
keeps it true: no strategy refers to another, and nothing but the registry refers to any.

| Role | In the backend |
| --- | --- |
| Registry | [`DataSourceRegistry`](../../backend/src/main/java/com/addf/backend/armature/datasource/DataSourceRegistry.java), built by Spring from every `DataSourceStrategy` bean; two beans with one `@type` stop startup |
| Strategy | [`DataSourceStrategy`](../../backend/src/main/java/com/addf/backend/armature/datasource/DataSourceStrategy.java) |
| ConcreteStrategy | [`StaticJsonSource`](../../backend/src/main/java/com/addf/backend/armature/datasource/StaticJsonSource.java), [`RestSource`](../../backend/src/main/java/com/addf/backend/armature/datasource/RestSource.java), [`McpToolSource`](../../backend/src/main/java/com/addf/backend/armature/capability/McpToolSource.java) (INC-07b, in the capability module, since the servers it names are a manifest's), [`A2aSkillSource`](../../backend/src/main/java/com/addf/backend/armature/capability/A2aSkillSource.java) (INC-08d, beside it, since the agents it names are a manifest's), [`DatasetSource`](../../backend/src/main/java/com/addf/backend/armature/datasource/DatasetSource.java) (INC-14b), which stands for the source its dataset describes, through `resolve`, so it does not know `RestSource` |
| Client | [`GadgetDataService`](../../backend/src/main/java/com/addf/backend/armature/datasource/GadgetDataService.java), which also shapes every answer the same way (`select`, then `map` or `summarize`), so strategies stay small |

The `armature-add-data-source` skill walks through adding one.

## Fifth example: A2A skills (INC-08, backend)

A peer agent asks Armature for a goal level skill by its id, and the agent card lists the same skills, so the card
can never offer one the agent cannot carry out.

| Role | In the backend |
| --- | --- |
| Registry and Context | [`ArmatureAgentExecutor`](../../backend/src/main/java/com/addf/backend/armature/a2a/ArmatureAgentExecutor.java), built from every `SkillHandler` bean; two handlers for one id stop startup |
| Strategy | [`SkillHandler`](../../backend/src/main/java/com/addf/backend/armature/a2a/SkillHandler.java) |
| ConcreteStrategy | [`ComposeBoardSkill`](../../backend/src/main/java/com/addf/backend/armature/a2a/ComposeBoardSkill.java), [`AnswerWithGadgetSkill`](../../backend/src/main/java/com/addf/backend/armature/a2a/AnswerWithGadgetSkill.java), [`SummarizeBoardSkill`](../../backend/src/main/java/com/addf/backend/armature/a2a/SummarizeBoardSkill.java) |
| Client | [`ArmatureAgentCard`](../../backend/src/main/java/com/addf/backend/armature/a2a/ArmatureAgentCard.java) (lists them) and the SDK's request handler (runs them) |

## Class diagram

![Strategy with registry class diagram](strategy-registry.svg)

Source: [`strategy-registry.puml`](strategy-registry.puml).

## SOLID callout

**Open/Closed.** A new `@type` is one `register` call next to the new strategy; clients and other
strategies do not change. **Dependency inversion** follows when the strategy type is an interface
owned by the client (for example a future `DataSourceStrategy`), so the client never depends on
a concrete implementation.

## Tests that prove it

[`type-registry.test.ts`](../../web/packages/core/src/type-registry.test.ts): resolving a
registered type, reporting an unknown one with the types that are registered, refusing a
duplicate, and listing types.
[`ui-part-resolvers.test.ts`](../../web/packages/core/src/agent/ui-part-resolvers.test.ts): every
backend `componentType` has a resolver; each resolver against a fake `AgentActions` (found, not
found, row out of range); unknown part types pass through unchanged.

## Exercise

Create a `TypeRegistry` of number formatters keyed by `@type` (`Currency`, `Percentage`), then add
a third (`Duration`) and notice that neither the registry nor the code calling `resolve` changes.
