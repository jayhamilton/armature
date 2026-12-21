/**
 * What a board's stream says (INC-04c, `docs/api/event-stream.md`), as the hosts need it: which gadget's
 * data to read again, that the board's lifecycle changed, or that everything should be read again.
 */
export type BoardStreamEvent =
  | { readonly type: "gadget-data-changed"; readonly gadgetId: string; readonly dataHref: string }
  | { readonly type: "board-lifecycle"; readonly boardId: string; readonly to: string }
  | { readonly type: "reset" };

/** The part of the browser's `EventSource` the stream uses, so tests can stand in for it. */
export interface EventSourceLike {
  addEventListener(type: string, listener: (event: { data: string }) => void): void;
  close(): void;
}

export interface BoardEventStreamOptions {
  /** Where the backend is; `""` behind the host's own proxy. */
  readonly baseUrl: string;
  /** Opens a stream; the browser's `EventSource` by default, which reconnects with `Last-Event-ID` itself. */
  readonly open?: (url: string) => EventSourceLike;
}

/**
 * One stream per open board, shared by everything on the page that follows that board, and closed when
 * the last of them stops (ADR-0009: one stream per client, not per gadget).
 */
export class BoardEventStream {
  private readonly boards = new Map<string, { source: EventSourceLike; listeners: Set<(event: BoardStreamEvent) => void> }>();

  constructor(private readonly options: BoardEventStreamOptions) {}

  /**
   * Follows a board's events until the returned function is called.
   * @param boardId the board's UUID
   */
  follow(boardId: string, listener: (event: BoardStreamEvent) => void): () => void {
    let entry = this.boards.get(boardId);
    if (!entry) {
      const open = this.options.open ?? browserEventSource;
      const source = open(`${this.options.baseUrl}/eventStream?board=${encodeURIComponent(boardId)}`);
      const listeners = new Set<(event: BoardStreamEvent) => void>();
      const created = { source, listeners };
      const tell = (event: BoardStreamEvent): void => created.listeners.forEach((each) => each(event));
      source.addEventListener("gadget.data.changed", (message) => {
        const data = parse(message.data) as { gadgetInstance?: { id?: string }; _links?: { data?: { href?: string } } };
        const gadgetId = data.gadgetInstance?.id;
        const dataHref = data._links?.data?.href;
        if (gadgetId && dataHref) tell({ type: "gadget-data-changed", gadgetId, dataHref });
      });
      source.addEventListener("board.lifecycle", (message) => {
        const data = parse(message.data) as { to?: string };
        tell({ type: "board-lifecycle", boardId, to: data.to ?? "" });
      });
      source.addEventListener("reset", () => tell({ type: "reset" }));
      entry = created;
      this.boards.set(boardId, created);
    }
    entry.listeners.add(listener);
    const followed = entry;
    return () => {
      followed.listeners.delete(listener);
      if (followed.listeners.size === 0 && this.boards.get(boardId) === followed) {
        followed.source.close();
        this.boards.delete(boardId);
      }
    };
  }

  /** How many boards have an open stream. */
  get open(): number {
    return this.boards.size;
  }
}

/** The browser's `EventSource`, looked up when needed so this module also loads where there is none. */
function browserEventSource(url: string): EventSourceLike {
  const EventSourceClass = (globalThis as { EventSource?: new (url: string) => EventSourceLike }).EventSource;
  if (!EventSourceClass) {
    throw new Error("This environment has no EventSource; pass open to BoardEventStream.");
  }
  return new EventSourceClass(url);
}

function parse(data: string): unknown {
  try {
    return JSON.parse(data) as unknown;
  } catch {
    return {};
  }
}
