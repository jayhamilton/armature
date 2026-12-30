# Pattern catalog

Armature is teaching material: every class that implements a design pattern says so in code, and
this page is generated from those markers, so it always matches the source. Java types are marked
with `@DesignPattern` and `@SolidPrinciple`; TypeScript with the TSDoc tags `@pattern`, `@role`,
and `@principle`.

| Pattern | Page |
| --- | --- |
| Adapter | [adapter.md](adapter.md) |
| Builder | [builder.md](builder.md) |
| Chain of Responsibility | [chain-of-responsibility.md](chain-of-responsibility.md) |
| Composite | [composite.md](composite.md) |
| Interpreter and Specification | [interpreter-specification.md](interpreter-specification.md) |
| State | [state.md](state.md) |
| Strategy with registry | [strategy-registry.md](strategy-registry.md) |

Do not edit the sections below by hand. Regenerate them with:

- Java: `cd backend && ./mvnw test -Dtest=PatternCatalogTest -Dpatterns.write=true`
- TypeScript: `cd web/packages/core && npm run catalog`

CI fails when either section is out of date (`PatternCatalogTest` in the Backend workflow,
`npm run catalog:check` in the Web core workflow).

## Java

<!-- java-catalog:start -->
| Pattern | Role | Type | Principle |
| --- | --- | --- | --- |
| Adapter | Adapter | [`A2aPeers`](../../backend/src/main/java/com/addf/backend/armature/a2aclient/A2aPeers.java) |  |
| Adapter | Adapter | [`BoardScopedResources`](../../backend/src/main/java/com/addf/backend/armature/board/BoardScopedResources.java) |  |
| Adapter | Adapter | [`CapabilityContributions`](../../backend/src/main/java/com/addf/backend/armature/capability/CapabilityContributions.java) | Dependency inversion: Implements ports owned by the modules it extends. |
| Adapter | Adapter | [`CapabilityNavigation`](../../backend/src/main/java/com/addf/backend/armature/capability/CapabilityNavigation.java) | Dependency inversion: Implements the agent module's NavigableResources. |
| Adapter | Adapter | [`CapabilityTools`](../../backend/src/main/java/com/addf/backend/armature/capability/CapabilityTools.java) | Dependency inversion: Implements the agent module's ContributedToolProvider. |
| Adapter | Adapter | [`GadgetInstanceScopedResources`](../../backend/src/main/java/com/addf/backend/armature/board/GadgetInstanceScopedResources.java) |  |
| Adapter | Adapter | [`InMemoryAnswerRepository`](../../backend/src/main/java/com/addf/backend/armature/answer/internal/InMemoryAnswerRepository.java) |  |
| Adapter | Adapter | [`InMemoryAppearanceRepository`](../../backend/src/main/java/com/addf/backend/armature/identity/internal/InMemoryAppearanceRepository.java) |  |
| Adapter | Adapter | [`InMemoryAuditEventRepository`](../../backend/src/main/java/com/addf/backend/armature/audit/internal/InMemoryAuditEventRepository.java) |  |
| Adapter | Adapter | [`InMemoryBoardCompositionRepository`](../../backend/src/main/java/com/addf/backend/armature/board/internal/InMemoryBoardCompositionRepository.java) |  |
| Adapter | Adapter | [`InMemoryBoardRepository`](../../backend/src/main/java/com/addf/backend/armature/board/internal/InMemoryBoardRepository.java) |  |
| Adapter | Adapter | [`InMemoryCapabilityRepository`](../../backend/src/main/java/com/addf/backend/armature/capability/internal/InMemoryCapabilityRepository.java) |  |
| Adapter | Adapter | [`InMemoryDigestRepository`](../../backend/src/main/java/com/addf/backend/armature/channel/internal/InMemoryDigestRepository.java) |  |
| Adapter | Adapter | [`InMemoryHubSubscriptionRepository`](../../backend/src/main/java/com/addf/backend/armature/hub/internal/InMemoryHubSubscriptionRepository.java) |  |
| Adapter | Adapter | [`InMemoryIdentityStore`](../../backend/src/main/java/com/addf/backend/armature/identity/internal/InMemoryIdentityStore.java) |  |
| Adapter | Adapter | [`InMemoryNotificationPreferenceRepository`](../../backend/src/main/java/com/addf/backend/armature/channel/internal/InMemoryNotificationPreferenceRepository.java) |  |
| Adapter | Adapter | [`InMemoryPinnedAnswerRepository`](../../backend/src/main/java/com/addf/backend/armature/answer/internal/InMemoryPinnedAnswerRepository.java) |  |
| Adapter | Adapter | [`InMemoryRoleAssignmentStore`](../../backend/src/main/java/com/addf/backend/armature/identity/internal/InMemoryRoleAssignmentStore.java) |  |
| Adapter | Adapter | [`JdbcAnswerRepository`](../../backend/src/main/java/com/addf/backend/armature/answer/internal/JdbcAnswerRepository.java) |  |
| Adapter | Adapter | [`JdbcAppearanceRepository`](../../backend/src/main/java/com/addf/backend/armature/identity/internal/JdbcAppearanceRepository.java) |  |
| Adapter | Adapter | [`JdbcAuditEventRepository`](../../backend/src/main/java/com/addf/backend/armature/audit/internal/JdbcAuditEventRepository.java) |  |
| Adapter | Adapter | [`JdbcBoardCompositionRepository`](../../backend/src/main/java/com/addf/backend/armature/board/internal/jdbc/JdbcBoardCompositionRepository.java) |  |
| Adapter | Adapter | [`JdbcBoardRepository`](../../backend/src/main/java/com/addf/backend/armature/board/internal/jdbc/JdbcBoardRepository.java) |  |
| Adapter | Adapter | [`JdbcCapabilityRepository`](../../backend/src/main/java/com/addf/backend/armature/capability/internal/JdbcCapabilityRepository.java) |  |
| Adapter | Adapter | [`JdbcDigestRepository`](../../backend/src/main/java/com/addf/backend/armature/channel/internal/JdbcDigestRepository.java) |  |
| Adapter | Adapter | [`JdbcHubSubscriptionRepository`](../../backend/src/main/java/com/addf/backend/armature/hub/internal/JdbcHubSubscriptionRepository.java) |  |
| Adapter | Adapter | [`JdbcIdentityStore`](../../backend/src/main/java/com/addf/backend/armature/identity/internal/JdbcIdentityStore.java) |  |
| Adapter | Adapter | [`JdbcNotificationPreferenceRepository`](../../backend/src/main/java/com/addf/backend/armature/channel/internal/JdbcNotificationPreferenceRepository.java) |  |
| Adapter | Adapter | [`JdbcPinnedAnswerRepository`](../../backend/src/main/java/com/addf/backend/armature/answer/internal/JdbcPinnedAnswerRepository.java) |  |
| Adapter | Adapter | [`JdbcRoleAssignmentStore`](../../backend/src/main/java/com/addf/backend/armature/identity/internal/JdbcRoleAssignmentStore.java) |  |
| Adapter | Adapter | [`JsonbConverters`](../../backend/src/main/java/com/addf/backend/armature/board/internal/jdbc/JsonbConverters.java) |  |
| Adapter | Adapter | [`LocalActorResolver`](../../backend/src/main/java/com/addf/backend/armature/identity/internal/LocalActorResolver.java) |  |
| Adapter | Adapter | [`McpConnections`](../../backend/src/main/java/com/addf/backend/armature/mcpclient/McpConnections.java) |  |
| Adapter | Target | [`ActorResolver`](../../backend/src/main/java/com/addf/backend/armature/identity/ActorResolver.java) | Dependency inversion: Callers never see the provider's principal types. |
| Adapter | Target | [`AnswerRepository`](../../backend/src/main/java/com/addf/backend/armature/answer/AnswerRepository.java) | Liskov substitution: Every adapter passes AnswerRepositoryContract. |
| Adapter | Target | [`AppearanceRepository`](../../backend/src/main/java/com/addf/backend/armature/identity/AppearanceRepository.java) | Liskov substitution: Every adapter passes AppearanceRepositoryContract. |
| Adapter | Target | [`AuditEventRepository`](../../backend/src/main/java/com/addf/backend/armature/audit/AuditEventRepository.java) | Liskov substitution: Every adapter passes AuditEventRepositoryContract. |
| Adapter | Target | [`BoardCompositionRepository`](../../backend/src/main/java/com/addf/backend/armature/board/BoardCompositionRepository.java) | Liskov substitution: Every adapter passes BoardCompositionRepositoryContract. |
| Adapter | Target | [`BoardRepository`](../../backend/src/main/java/com/addf/backend/armature/board/BoardRepository.java) | Liskov substitution: Every adapter passes BoardRepositoryContract. |
| Adapter | Target | [`CapabilityRepository`](../../backend/src/main/java/com/addf/backend/armature/capability/CapabilityRepository.java) | Liskov substitution: Every adapter passes CapabilityRepositoryContract. |
| Adapter | Target | [`DigestRepository`](../../backend/src/main/java/com/addf/backend/armature/channel/DigestRepository.java) | Liskov substitution: Every adapter passes DigestRepositoryContract. |
| Adapter | Target | [`HubSubscriptionRepository`](../../backend/src/main/java/com/addf/backend/armature/hub/HubSubscriptionRepository.java) | Liskov substitution: Every adapter passes HubSubscriptionRepositoryContract. |
| Adapter | Target | [`IdentityStore`](../../backend/src/main/java/com/addf/backend/armature/identity/internal/IdentityStore.java) | Liskov substitution: Every adapter passes IdentityStoreContract. |
| Adapter | Target | [`NotificationPreferenceRepository`](../../backend/src/main/java/com/addf/backend/armature/channel/NotificationPreferenceRepository.java) | Liskov substitution: Every adapter passes NotificationPreferenceRepositoryContract. |
| Adapter | Target | [`OutboundChannel`](../../backend/src/main/java/com/addf/backend/armature/channel/OutboundChannel.java) | Liskov substitution: Every channel passes OutboundChannelContract. |
| Adapter | Target | [`PinnedAnswerRepository`](../../backend/src/main/java/com/addf/backend/armature/answer/PinnedAnswerRepository.java) | Liskov substitution: Every adapter passes PinnedAnswerRepositoryContract. |
| Adapter | Target | [`RoleAssignmentStore`](../../backend/src/main/java/com/addf/backend/armature/identity/internal/RoleAssignmentStore.java) | Liskov substitution: Every adapter passes RoleAssignmentStoreContract. |
| Adapter | Target | [`ScopedResources`](../../backend/src/main/java/com/addf/backend/armature/identity/ScopedResources.java) | Dependency inversion: Identity owns the question; the resource's module answers it. |
| Builder | Builder | [`BoardCompositionLinks`](../../backend/src/main/java/com/addf/backend/armature/board/BoardCompositionLinks.java) | Single responsibility: The one place that decides a composition's links. |
| Builder | Builder | [`BoardLinks`](../../backend/src/main/java/com/addf/backend/armature/board/BoardLinks.java) | Single responsibility: The one place that decides which links appear. |
| Builder | Builder | [`CapabilityLinks`](../../backend/src/main/java/com/addf/backend/armature/capability/CapabilityLinks.java) | Single responsibility: The one place that decides a capability's links. |
| Builder | Builder | [`PinnedAnswerLinks`](../../backend/src/main/java/com/addf/backend/armature/answer/PinnedAnswerLinks.java) | Single responsibility: The one place that decides an answer's links. |
| Builder | Builder | [`ProblemBuilder`](../../backend/src/main/java/com/addf/backend/armature/problem/ProblemBuilder.java) | Single responsibility: The only place a problem body is made. |
| Chain of Responsibility | Client | [`ChannelRouter`](../../backend/src/main/java/com/addf/backend/armature/channel/ChannelRouter.java) | Single responsibility: Routing apart from rendering and delivery. |
| Chain of Responsibility | Client | [`FallbackChatModel`](../../backend/src/main/java/com/addf/backend/armature/model/FallbackChatModel.java) | Open/Closed: Providers join by configuration. |
| Composite | Composite | [`CompositeHelpCatalog`](../../backend/src/main/java/com/addf/backend/armature/help/internal/CompositeHelpCatalog.java) | Liskov substitution: Answers as one catalog, whatever its parts. |
| Composite | Composite | [`HybridHelpRetriever`](../../backend/src/main/java/com/addf/backend/armature/help/internal/HybridHelpRetriever.java) | Liskov substitution: With no embedding model it answers as keywords alone. |
| Decorator | Decorator | [`MeteredModelProvider`](../../backend/src/main/java/com/addf/backend/armature/model/MeteredModelProvider.java) | Single responsibility: Counts and times; neither answers nor chooses. |
| Decorator | Decorator | [`TenantDataSource`](../../backend/src/main/java/com/addf/backend/armature/identity/internal/TenantDataSource.java) | Open/Closed: Repositories keep their SQL; the connection carries the tenant. |
| Interpreter and Specification | AbstractExpression | [`Specification`](../../backend/src/main/java/com/addf/backend/armature/tmf/Specification.java) | Single responsibility: Decides whether a resource matches; nothing else. |
| Interpreter and Specification | Client | [`AccessPolicy`](../../backend/src/main/java/com/addf/backend/armature/identity/AccessPolicy.java) | Single responsibility: Decides access; does not resolve roles or write refusals. |
| Interpreter and Specification | Client | [`WhenClause`](../../backend/src/main/java/com/addf/backend/armature/capability/WhenClause.java) | Open/Closed: A new operator is a new expression node. |
| Interpreter and Specification | NonterminalExpression | [`AllOf`](../../backend/src/main/java/com/addf/backend/armature/tmf/AllOf.java) |  |
| Interpreter and Specification | Parser | [`FilterParser`](../../backend/src/main/java/com/addf/backend/armature/tmf/FilterParser.java) |  |
| Interpreter and Specification | Specification | [`AccessRule`](../../backend/src/main/java/com/addf/backend/armature/identity/AccessRule.java) | Open/Closed: A new access rule is a new record; existing rules do not change. |
| Interpreter and Specification | TerminalExpression | [`AnyOf`](../../backend/src/main/java/com/addf/backend/armature/tmf/AnyOf.java) |  |
| Interpreter and Specification | TerminalExpression | [`Compare`](../../backend/src/main/java/com/addf/backend/armature/tmf/Compare.java) |  |
| State | ConcreteState | [`Archived`](../../backend/src/main/java/com/addf/backend/armature/board/Archived.java) | Open/Closed: Archived refuses every event. |
| State | ConcreteState | [`Draft`](../../backend/src/main/java/com/addf/backend/armature/board/Draft.java) | Open/Closed: Draft allows only publish and discard. |
| State | ConcreteState | [`Locked`](../../backend/src/main/java/com/addf/backend/armature/board/Locked.java) | Open/Closed: Locked allows only unlock. |
| State | ConcreteState | [`Published`](../../backend/src/main/java/com/addf/backend/armature/board/Published.java) | Open/Closed: Published allows only lock and archive. |
| State | Context | [`BoardCompositionLifecycle`](../../backend/src/main/java/com/addf/backend/armature/board/BoardCompositionLifecycle.java) | Open/Closed: Delegates every decision to the current state. |
| State | Context | [`BoardLifecycle`](../../backend/src/main/java/com/addf/backend/armature/board/BoardLifecycle.java) | Open/Closed: Delegates every decision to the current state. |
| State | Context | [`CapabilityLifecycle`](../../backend/src/main/java/com/addf/backend/armature/capability/CapabilityLifecycle.java) | Open/Closed: Delegates every decision to the current state. |
| State | Context | [`LifecycleEngine`](../../backend/src/main/java/com/addf/backend/armature/lifecycle/LifecycleEngine.java) | Dependency inversion: Callers depend on this port, not on a lifecycle's concrete states. |
| State | Context | [`PinnedAnswerLifecycle`](../../backend/src/main/java/com/addf/backend/armature/answer/PinnedAnswerLifecycle.java) | Open/Closed: Delegates every decision to the current state. |
| State | State | [`BoardState`](../../backend/src/main/java/com/addf/backend/armature/board/BoardState.java) | Open/Closed: A new board state is a new class; no existing state changes. |
| State | State | [`CapabilityState`](../../backend/src/main/java/com/addf/backend/armature/capability/CapabilityState.java) | Open/Closed: A new capability state is a new record. |
| State | State | [`CompositionState`](../../backend/src/main/java/com/addf/backend/armature/board/CompositionState.java) | Open/Closed: A new composition state is a new record. |
| State | State | [`PinnedAnswerState`](../../backend/src/main/java/com/addf/backend/armature/answer/PinnedAnswerState.java) | Open/Closed: A new pinned answer state is a new record. |
| Strategy with registry | ConcreteStrategy | [`A2aSkillSource`](../../backend/src/main/java/com/addf/backend/armature/capability/A2aSkillSource.java) |  |
| Strategy with registry | ConcreteStrategy | [`DatasetSource`](../../backend/src/main/java/com/addf/backend/armature/datasource/DatasetSource.java) |  |
| Strategy with registry | ConcreteStrategy | [`JsonPatch`](../../backend/src/main/java/com/addf/backend/armature/tmf/JsonPatch.java) |  |
| Strategy with registry | ConcreteStrategy | [`McpToolSource`](../../backend/src/main/java/com/addf/backend/armature/capability/McpToolSource.java) |  |
| Strategy with registry | ConcreteStrategy | [`MergePatch`](../../backend/src/main/java/com/addf/backend/armature/tmf/MergePatch.java) |  |
| Strategy with registry | ConcreteStrategy | [`RestSource`](../../backend/src/main/java/com/addf/backend/armature/datasource/RestSource.java) |  |
| Strategy with registry | ConcreteStrategy | [`StaticJsonSource`](../../backend/src/main/java/com/addf/backend/armature/datasource/StaticJsonSource.java) |  |
| Strategy with registry | Context | [`ArmatureAgentExecutor`](../../backend/src/main/java/com/addf/backend/armature/a2a/ArmatureAgentExecutor.java) | Open/Closed: Finds skills by id; a new skill needs no change here. |
| Strategy with registry | Registry | [`DataSourceRegistry`](../../backend/src/main/java/com/addf/backend/armature/datasource/DataSourceRegistry.java) | Open/Closed: Registering a data source is declaring its bean. |
| Strategy with registry | Registry | [`PatchStrategies`](../../backend/src/main/java/com/addf/backend/armature/tmf/PatchStrategies.java) |  |
| Strategy with registry | Strategy | [`ChannelRenderer`](../../backend/src/main/java/com/addf/backend/armature/channel/ChannelRenderer.java) | Interface segregation: Rendering is apart from delivery. |
| Strategy with registry | Strategy | [`DataSourceStrategy`](../../backend/src/main/java/com/addf/backend/armature/datasource/DataSourceStrategy.java) | Open/Closed: A new kind of data source is a new class registered by @type. |
| Strategy with registry | Strategy | [`HubAudience`](../../backend/src/main/java/com/addf/backend/armature/hub/HubAudience.java) | Open/Closed: A new event family is a new audience. |
| Strategy with registry | Strategy | [`ModelProvider`](../../backend/src/main/java/com/addf/backend/armature/model/ModelProvider.java) | Dependency inversion: The assistant sees a ChatModel, never a provider. |
| Strategy with registry | Strategy | [`PatchStrategy`](../../backend/src/main/java/com/addf/backend/armature/tmf/PatchStrategy.java) | Open/Closed: A new patch format is a new class. |
| Strategy with registry | Strategy | [`SkillHandler`](../../backend/src/main/java/com/addf/backend/armature/a2a/SkillHandler.java) | Open/Closed: A new skill is a new handler; the executor and card do not change. |
<!-- java-catalog:end -->

## TypeScript

<!-- ts-catalog:start -->
| Pattern | Role | Symbol | Principle |
| --- | --- | --- | --- |
| Adapter | Adapter | [`IndexedDbBoardStore`](../../web/packages/core/src/boards/indexeddb-board-store.ts) |  |
| Adapter | Adapter | [`MemoryBoardStore`](../../web/packages/core/src/boards/memory-board-store.ts) |  |
| Adapter | Target | [`BoardStore`](../../web/packages/core/src/boards/board-store.ts) | Liskov substitution: every adapter passes the same contract |
| State | Context | [`createAssistantRunMachine`](../../web/packages/core/src/agent/assistant-run-machine.ts) | Open/Closed: hosts react to states, never to the AG-UI events themselves |
| State | Context | [`createBoardEditingMachine`](../../web/packages/core/src/boards/board-editing-machine.ts) | Open/Closed: hosts react to states, never to what the board's state is called |
| State | Context | [`createSyncMachine`](../../web/packages/core/src/boards/sync-machine.ts) | Open/Closed: hosts react to states, never to how a flush ended |
| Strategy with registry | ConcreteStrategy | [`resolveA2uiCard`](../../web/packages/core/src/agent/ui-part-resolvers.ts) | Open/Closed: one part type, registered by its componentType. |
| Strategy with registry | ConcreteStrategy | [`resolveAnswer`](../../web/packages/core/src/agent/ui-part-resolvers.ts) | Open/Closed: one part type, registered by its componentType. |
| Strategy with registry | ConcreteStrategy | [`resolveBoardComposition`](../../web/packages/core/src/agent/ui-part-resolvers.ts) | Open/Closed: one part type, registered by its componentType. |
| Strategy with registry | ConcreteStrategy | [`resolveBoardList`](../../web/packages/core/src/agent/ui-part-resolvers.ts) | Open/Closed: one part type, registered by its componentType. |
| Strategy with registry | ConcreteStrategy | [`resolveGadgetMove`](../../web/packages/core/src/agent/ui-part-resolvers.ts) | Open/Closed: one part type, registered by its componentType. |
| Strategy with registry | ConcreteStrategy | [`resolveGadgetRemove`](../../web/packages/core/src/agent/ui-part-resolvers.ts) | Open/Closed: one part type, registered by its componentType. |
| Strategy with registry | ConcreteStrategy | [`resolveGadgetSuggestion`](../../web/packages/core/src/agent/ui-part-resolvers.ts) | Open/Closed: one part type, registered by its componentType. |
| Strategy with registry | ConcreteStrategy | [`resolveHelpSources`](../../web/packages/core/src/agent/ui-part-resolvers.ts) | Open/Closed: one part type, registered by its componentType. |
| Strategy with registry | ConcreteStrategy | [`resolveRowAdd`](../../web/packages/core/src/agent/ui-part-resolvers.ts) | Open/Closed: one part type, registered by its componentType. |
| Strategy with registry | ConcreteStrategy | [`resolveRowLayout`](../../web/packages/core/src/agent/ui-part-resolvers.ts) | Open/Closed: one part type, registered by its componentType. |
| Strategy with registry | Registry | [`CHANGE_KINDS`](../../web/packages/core/src/boards/board-changes.ts) | Open/Closed: a new change is a new entry, the engine is unchanged |
| Strategy with registry | Registry | [`ThemeRegistry`](../../web/packages/core/src/theme/theme-registry.ts) | Open/Closed: a new theme is a new entry; hosts never branch on a theme's id. |
| Strategy with registry | Registry | [`TypeRegistry`](../../web/packages/core/src/type-registry.ts) | Open/Closed: a new `@type` is a new registration; callers never branch on type. |
<!-- ts-catalog:end -->
