export { TypeRegistry, type Resolution } from "./type-registry.js";

export {
  parsePayload,
  UI_PART_EVENT,
  type AgentBoard,
  type AgentBoardGadgetEntry,
  type AgentGadget,
  type AgentGadgetLibraryEntry,
  type AgentProperty,
  type AgentPropertyPage,
  type AgentRequest,
  type AgentUiPart,
  type AgUiEvent,
} from "./agent/ag-ui.js";
export { SseFrameParser } from "./agent/sse-frame-parser.js";
export { AgentChatError, streamChat, type StreamChatOptions } from "./agent/agent-client.js";
export { buildAgentRequest, gadgetsOn, type ConversationMessage } from "./agent/build-agent-request.js";
export {
  applyPropertyValues,
  findGadgetByTitle,
  type AgentActions,
  type BoardSummary,
  type GadgetMoveDirection,
} from "./agent/agent-actions.js";
export {
  applyA2uiAction,
  createUiPartResolvers,
  resolveAnswer,
  resolveBoardComposition,
  resolveUiPart,
  type A2uiResolution,
  type ResolvedPart,
  type UiPartResolver,
} from "./agent/ui-part-resolvers.js";

export {
  compositionActions,
  CompositionClient,
  describeChange,
  describeFields,
  type BoardChange,
  type BoardCompositionResource,
  type CompositionAction,
  type FieldChange,
  type CompositionClientOptions,
} from "./agent/board-composition.js";
export {
  answerConfig,
  AnswerClient,
  canPin,
  canRefresh,
  type AnswerClientOptions,
  type AnswerResource,
  type PinnedAnswerResource,
  type ResourceRef,
} from "./agent/answer.js";
export {
  createAssistantRunMachine,
  startAssistantRun,
  type AssistantRunHandle,
  type AssistantRunState,
  type AssistantRunView,
} from "./agent/assistant-run-machine.js";
export { explainProblemPrompt } from "./agent/explain-problem.js";

export {
  CapabilityClient,
  canConfigure,
  canUnregister,
  commandOutcome,
  commandsOf,
  contributionSummary,
  hasLinkRelation,
  isContributed,
  LIFECYCLE_RELATIONS,
  lifecycleSteps,
  settingsChanges,
  type CapabilityClientOptions,
  type CapabilityConfiguration,
  type CapabilityResource,
  type CommandLink,
  type CommandResult,
  type GadgetTypeResource,
  type LifecycleRelation,
} from "./capability/capability.js";

export { GadgetDataClient, type GadgetDataClientOptions, type GadgetDataResource } from "./data/gadget-data.js";
export {
  BoardEventStream,
  type BoardEventStreamOptions,
  type BoardStreamEvent,
  type EventSourceLike,
} from "./data/board-event-stream.js";

export { loadMcpApp, type McpApp, type McpAppClient } from "./mcp-apps/load-mcp-app.js";
export { mountMcpApp, type MountMcpAppCallbacks } from "./mcp-apps/mount-mcp-app.js";
export {
  appLinkOf,
  checkViewMessage,
  isAllowedLink,
  MAX_VIEW_MESSAGE,
  McpAppGadgetClient,
  toolResultFrom,
  ValidatingTransport,
  type McpAppGadgetClientOptions,
  type McpAppResource,
  type McpCallToolResult,
  type RefusedViewMessage,
  type ViewMessageCheck,
} from "./mcp-apps/app-gadget.js";
export { mountMcpAppGadget, type MountedMcpAppGadget, type MountMcpAppGadgetOptions } from "./mcp-apps/mount-app-gadget.js";

export type { A2uiNode } from "./a2ui/a2ui.js";

export {
  isProblem,
  PROBLEM_TYPE_BASE,
  ProblemError,
  readProblem,
  type FieldProblem,
  type Problem,
} from "./problem/problem.js";
export { presentProblem, type PresentedProblem, type ProblemAction } from "./problem/present-problem.js";

export { DatasetClient, pickableSources, type PickableSources, type DatasetCatalog, type DatasetDefinition, type DatasetPreview, type DatasetResource, type DatasetShape } from "./data/datasets.js";
export { EndpointClient, type ApprovedHostResource, type EndpointCatalog, type EndpointResource, type EndpointTestResult, type EndpointWrite } from "./data/endpoints.js";
export { followGadgetData, type FollowedGadgetData, type GadgetDataState, type GadgetDataSync } from "./data/follow-gadget-data.js";

export {
  applyPatch,
  JsonPatchError,
  parsePointer,
  type JsonPatchOperation,
  type JsonValue,
} from "./json-patch/json-patch.js";

export {
  boardHref,
  gadgetHref,
  rowHref,
  type BoardDetails,
  type BoardResource,
  type ColumnResource,
  type GadgetInstanceResource,
  type Link,
  type Links,
  type Ref,
  type RowResource,
} from "./boards/board-resources.js";
export {
  BOARD_ROLES,
  memberLabel,
  roleName,
  SharingClient,
  sharingView,
  type BoardRoleId,
  type Member,
  type RoleAssignment,
  type ShareRow,
  type SharingClientOptions,
  type SharingTarget,
  type SharingView,
} from "./boards/sharing.js";
export { BOARD_ACTIONS, boardActions, isTransition, TRANSITIONS, type BoardAction, type Transition } from "./boards/board-actions.js";
export {
  createBoardEditingMachine,
  startBoardEditing,
  type BoardEditingEvent,
  type BoardEditingHandle,
  type BoardEditingState,
  type BoardEditingView,
} from "./boards/board-editing-machine.js";
export {
  BoardApi,
  detailsPatch,
  parseVersion,
  type BoardApiOptions,
  type ChangeRequest,
  type Credentials,
  type Versioned,
} from "./boards/board-api.js";
export type { BoardCopy, BoardStore, PendingChange, Trouble } from "./boards/board-store.js";
export { MemoryBoardStore } from "./boards/memory-board-store.js";
export { CHANGE_KINDS, type ChangeKind, type ChangeKindName, type GadgetChange, type GadgetPlacement } from "./boards/board-changes.js";
export { BoardSync, type BoardSyncOptions, type FlushResult } from "./boards/board-sync.js";
export { createSyncMachine, startSyncMachine, type SyncEvent, type SyncHandle, type SyncState, type SyncStatus } from "./boards/sync-machine.js";
export { IndexedDbBoardStore } from "./boards/indexeddb-board-store.js";
export { connectTo, sessionCredentials, SIGN_IN_PATH, type BackendConnection } from "./boards/backend-session.js";
export { HostBoardRepository, type PreferenceStorage } from "./boards/host-board-repository.js";
export {
  cardSettingProperties,
  CHART_FINDING,
  chartFindingProperty,
  setsCardSettings,
  TRANSPARENT_BACKGROUND,
  withCardSettings,
  type CardSettingPage,
  type CardSettingProperty,
} from "./boards/card-settings.js";
export { libraryPurpose, sentenceTitle, shownSubtitle } from "./boards/type-subtitles.js";
export { BOARD_ILLUSTRATIONS, boardIllustration, NO_ILLUSTRATION, PICKED_ILLUSTRATIONS } from "./boards/board-illustration.js";
export { HostSync, type HostEnvironment, type SyncedBoards, type SyncView } from "./boards/host-sync.js";
export { boardCommands, boardStateName, type BoardCommand, type CommandConfirmation } from "./boards/board-commands.js";
export { HostBoardEditing, type EditableBoards, type HostEditingView } from "./boards/host-board-editing.js";
export {
  gadgetProperties,
  hostGadgetOf,
  migrateLegacyBoards,
  numberOf,
  replaceRows,
  toHostBoard,
  uuidFor,
  type BoardPreferences,
  type HostBoard,
  type HostColumn,
  type HostGadget,
  type HostRow,
  type HostTab,
  type LegacyBoardCollection,
} from "./boards/host-boards.js";
export * from "./boards/gadget-move.js";
export * from "./boards/what-changed.js";
export * from "./boards/row-layouts.js";
export { helpPagePath, helpPanelLinks, settingsTabHelp } from "./help/help-panel-links.js";
export type { HelpTopic } from "./help/help-panel-links.js";
export {
  assistantReplyLinks,
  findHeading,
  headingAnchor,
  helpLinkTarget,
  helpPanelTarget,
  helpSourcesOf,
  HELP_PANEL,
  HELP_SOURCES,
} from "./help/help-sources.js";
export type { HelpSource, HelpSources } from "./help/help-sources.js";

export { DEFAULT_THEME_ID, THEME_TOKENS, type ThemeDefinition, type ThemeMode, type ThemeToken } from "./theme/theme.js";
export { BUILT_IN_THEMES } from "./theme/theme-catalog.js";
export { ThemeRegistry, themes, themeStyle } from "./theme/theme-registry.js";
export { colorDifference, contrastRatio, NEIGHBOR_DIFFERENCE, readabilityProblems, TEXT_CONTRAST } from "./theme/readability.js";
export { AppearanceClient, reconcileAppearance, type AppearanceClientOptions, type AppearanceResource } from "./theme/appearance-client.js";
