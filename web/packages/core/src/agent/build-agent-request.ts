import type { AgentBoard, AgentGadget, AgentMessage, AgentRequest } from "./ag-ui.js";

/** A message as the hosts' panels keep it. */
export interface ConversationMessage {
  role: AgentMessage["role"];
  content?: string;
}

/** How many earlier messages are sent, and how much of each; the backend has the same limits. */
const HISTORY = 6;
const HISTORY_TEXT = 2_000;

/**
 * Builds the body of a chat request from what the user typed and what the host is showing.
 *
 * The gadget library grounds `add_gadget`'s `componentType` in types that exist, and the board's
 * gadgets ground `move_gadget` and `remove_gadget`'s `gadgetQuery` in real titles, so the model
 * picks from what is there instead of inventing names. The board's `href` lets the assistant read and
 * change the board on screen, and the end of the conversation gives "put that in the text gadget" its "that".
 */
export function buildAgentRequest(
  message: string,
  board: AgentBoard | undefined,
  library: readonly AgentGadget[],
  conversation: readonly ConversationMessage[] = [],
): AgentRequest {
  return {
    message,
    boardContext: {
      boardId: board?.id,
      boardTitle: board?.title,
      activeTab: undefined,
      boardHref: board?.href,
    },
    gadgetLibrary: library.map((gadget) => ({
      componentType: gadget.componentType,
      title: gadget.title,
      subtitle: gadget.subtitle,
      description: gadget.description,
      propertyPages: gadget.propertyPages,
    })),
    boardGadgets: gadgetsOn(board).map((gadget) => ({
      instanceId: gadget.instanceId,
      title: gadget.title,
      componentType: gadget.componentType,
    })),
    history: conversation
      .filter((said) => said.content?.trim())
      .slice(-HISTORY)
      .map((said) => ({ role: said.role, text: said.content!.slice(0, HISTORY_TEXT) }) satisfies AgentMessage),
  };
}

/** Every gadget on a board, row by row and column by column. */
export function gadgetsOn<G extends AgentGadget>(board: AgentBoard<G> | undefined): G[] {
  return (board?.rows ?? []).flatMap((row) => row.columns.flatMap((column) => column.gadgets));
}
