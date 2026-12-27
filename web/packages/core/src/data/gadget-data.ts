import { ProblemError, readProblem } from "../problem/problem.js";

/** A gadget's data as `GET /gadgetInstance/{id}/data` answers it (INC-04a). */
export interface GadgetDataResource {
  readonly "@type": "GadgetData";
  readonly gadgetInstance: { readonly id: string; readonly href: string };
  readonly dataSource: { readonly "@type": string; readonly updateMode: "push" | "poll" | "none"; readonly endpoint?: { readonly id: string }; readonly dataset?: { readonly id: string } };
  readonly value: unknown;
  readonly fetchedAt: string;
  /** `self`, `gadgetInstance`, and the commands the gadget offers now (`arm:command`, INC-06c). */
  readonly _links?: Readonly<Record<string, unknown>>;
}

export interface GadgetDataClientOptions {
  /** Where the backend is; `""` behind the host's own proxy. */
  readonly baseUrl: string;
  readonly headers?: (method: string) => Record<string, string>;
  readonly fetch?: typeof fetch;
}

/**
 * Reads gadgets' data through their `arm:data` links with the host's session. It remembers each answer
 * with its `ETag`, so reading again after a `gadget.data.changed` that changed nothing costs a `304`.
 */
export class GadgetDataClient {
  private readonly cache = new Map<string, { etag: string; resource: GadgetDataResource }>();

  constructor(private readonly options: GadgetDataClientOptions) {}

  /**
   * The gadget's data, or `undefined` when the server says it has no data source.
   * @throws ProblemError when the data source cannot be used or did not answer
   */
  async read(dataHref: string): Promise<GadgetDataResource | undefined> {
    const doFetch = this.options.fetch ?? globalThis.fetch.bind(globalThis);
    const cached = this.cache.get(dataHref);
    const response = await doFetch(`${this.options.baseUrl}${dataHref}`, {
      headers: { Accept: "application/json", ...this.options.headers?.("GET"), ...(cached ? { "If-None-Match": cached.etag } : {}) },
      credentials: "same-origin",
    });
    if (response.status === 304 && cached) {
      return cached.resource;
    }
    if (response.status === 404) {
      this.cache.delete(dataHref);
      return undefined;
    }
    if (!response.ok) {
      throw new ProblemError(await readProblem(response));
    }
    const resource = (await response.json()) as GadgetDataResource;
    const etag = response.headers.get("ETag");
    if (etag) {
      this.cache.set(dataHref, { etag, resource });
    }
    return resource;
  }
}
