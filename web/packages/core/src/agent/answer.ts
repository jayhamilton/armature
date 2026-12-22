import { ProblemError, readProblem } from "../problem/problem.js";

/** A reference as the backend writes one: `id`, `href`, and the resource's `@type`. */
export interface ResourceRef {
  readonly id: string;
  readonly href: string;
  readonly "@type"?: string;
}

/**
 * Something the assistant answered with data (SPEC-INC-05, 05a): the question, the gadget that shows the
 * answer, the data when it was answered, and the links that say what may be done with it now.
 */
export interface AnswerResource {
  readonly id: string;
  readonly href: string;
  readonly question: string;
  readonly gadget: {
    readonly type: string;
    readonly title: string;
    readonly properties: Readonly<Record<string, unknown>>;
  };
  readonly value: unknown;
  readonly answeredAt: string;
  readonly _links?: Readonly<Record<string, unknown>>;
}

/** An answer pinned to a board (05b): kept current on the server, `FRESH`, `STALE`, `REFRESHING`, or `FAILED`. */
export interface PinnedAnswerResource {
  readonly id: string;
  readonly href: string;
  readonly question: string;
  readonly state: "FRESH" | "STALE" | "REFRESHING" | "FAILED";
  readonly value: unknown;
  readonly refreshedAt: string;
  readonly failure?: { readonly type: string; readonly title: string; readonly detail?: string };
  readonly answer: ResourceRef;
  readonly board: ResourceRef;
  readonly gadgetInstance: ResourceRef;
  readonly _links?: Readonly<Record<string, unknown>>;
}

/**
 * The answer's gadget as an element takes it (ADR-0015): its title and each property value by key, from
 * the library entry the backend stored under `properties.gadget`.
 */
export function answerConfig(answer: AnswerResource): Record<string, unknown> {
  const stored = answer.gadget.properties["gadget"] as
    | { propertyPages?: { properties?: { key?: string; value?: unknown }[] }[] }
    | undefined;
  const config: Record<string, unknown> = { title: answer.gadget.title };
  for (const page of stored?.propertyPages ?? []) {
    for (const property of page.properties ?? []) {
      if (property.key) config[property.key] = property.value;
    }
  }
  config["title"] = answer.gadget.title;
  return config;
}

/** Whether the answer offers `arm:pin` now; never decided from anything but its links (ADR-0004). */
export function canPin(answer: AnswerResource): boolean {
  return hrefOf(answer._links, "arm:pin") !== undefined;
}

/** Whether the pinned answer offers `arm:refresh` now. */
export function canRefresh(pinned: PinnedAnswerResource): boolean {
  return hrefOf(pinned._links, "arm:refresh") !== undefined;
}

export interface AnswerClientOptions {
  /** Where the backend is; `""` behind the host's own proxy. */
  readonly baseUrl: string;
  /** Headers for a request, by method: the session's CSRF token on a change. */
  readonly headers?: (method: string) => Record<string, string>;
  readonly fetch?: typeof fetch;
}

/**
 * Reads answers and pinned answers, and follows their links (`arm:pin`, `arm:pinnedAnswer`,
 * `arm:refresh`), as the signed in person.
 *
 * @throws ProblemError for a refusal, such as `answer-already-pinned` or `board-read-only`
 */
export class AnswerClient {
  constructor(private readonly options: AnswerClientOptions) {}

  async load(href: string): Promise<AnswerResource> {
    return this.send<AnswerResource>("GET", href);
  }

  /** The pinned answer this answer became, if it is pinned. */
  async pinnedFrom(answer: AnswerResource): Promise<PinnedAnswerResource | undefined> {
    const href = hrefOf(answer._links, "arm:pinnedAnswer");
    return href ? this.send<PinnedAnswerResource>("GET", href) : undefined;
  }

  /**
   * Pins the answer through its own `arm:pin` link, to `boardId` when given, else to the board the
   * backend chooses (the one last pinned to, or a new one).
   */
  async pin(answer: AnswerResource, boardId?: string): Promise<PinnedAnswerResource> {
    const href = hrefOf(answer._links, "arm:pin");
    if (!href) {
      throw new Error("The answer offers no pin now.");
    }
    return this.send<PinnedAnswerResource>("POST", href, boardId ? { board: { id: boardId } } : undefined);
  }

  /** Refreshes a pinned answer through its `arm:refresh` link. */
  async refresh(pinned: PinnedAnswerResource): Promise<PinnedAnswerResource> {
    const href = hrefOf(pinned._links, "arm:refresh");
    if (!href) {
      throw new Error("The pinned answer offers no refresh now.");
    }
    return this.send<PinnedAnswerResource>("POST", href);
  }

  private async send<T>(method: string, href: string, body?: unknown): Promise<T> {
    const doFetch = this.options.fetch ?? globalThis.fetch.bind(globalThis);
    const response = await doFetch(`${this.options.baseUrl}${href}`, {
      method,
      headers: {
        Accept: "application/json",
        ...(body === undefined ? {} : { "Content-Type": "application/json" }),
        ...this.options.headers?.(method),
      },
      ...(body === undefined ? {} : { body: JSON.stringify(body) }),
      credentials: "same-origin",
    });
    if (!response.ok) {
      throw new ProblemError(await readProblem(response));
    }
    return (await response.json()) as T;
  }
}

function hrefOf(links: Readonly<Record<string, unknown>> | undefined, relation: string): string | undefined {
  const link = links?.[relation] as { href?: string } | undefined;
  return link?.href;
}
