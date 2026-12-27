import { hasLinkRelation } from "../capability/capability.js";
import { ProblemError, readProblem } from "../problem/problem.js";
import type { GadgetDataClientOptions } from "./gadget-data.js";

/** An endpoint as `/api/endpoints` lists it. Its credential's value is never sent to a browser. */
export interface EndpointResource {
  readonly id: string;
  readonly name: string;
  readonly address: string;
  readonly description: string;
  readonly tags: readonly { facet: string; name: string }[];
  readonly authType: "none" | "header" | "basic";
  readonly authHeaderName?: string;
  readonly credentialUser?: string;
}

/** What a form sends to save or test an endpoint; the only place a credential's value appears. */
export type EndpointWrite = Omit<EndpointResource, "id"> & { readonly credentialValue?: string };

export interface EndpointCatalog {
  readonly endpoints: EndpointResource[];
  /** Whether the person may define, change, and test endpoints: the list offers `arm:create`. */
  readonly canChange: boolean;
}

/** What an endpoint answered when it was tested, with long lists and texts cut short. */
export interface EndpointTestResult {
  readonly milliseconds: number;
  readonly value: unknown;
  readonly shortened: boolean;
}

const PATH = "/api/endpoints";

/** Lists, changes, and tests the endpoints gadgets can read (INC-14a). Every refusal is a {@link ProblemError}. */
export class EndpointClient {
  constructor(private readonly options: GadgetDataClientOptions) {}

  async catalog(): Promise<EndpointCatalog> {
    const response = await this.send("GET", PATH);
    return {
      endpoints: (await response.json()) as EndpointResource[],
      canChange: hasLinkRelation(response.headers.get("Link"), "arm:create"),
    };
  }

  async create(endpoint: EndpointWrite): Promise<EndpointResource> {
    return (await this.send("POST", PATH, endpoint)).json() as Promise<EndpointResource>;
  }

  /** A blank `credentialValue` keeps the saved one. */
  async update(id: string, endpoint: EndpointWrite): Promise<EndpointResource> {
    return (await this.send("PUT", `${PATH}/${encodeURIComponent(id)}`, endpoint)).json() as Promise<EndpointResource>;
  }

  async remove(id: string): Promise<void> {
    await this.send("DELETE", `${PATH}/${encodeURIComponent(id)}`);
  }

  /** Reads the endpoint as described, without saving it. With `id`, a blank credential means that endpoint's saved one. */
  async test(endpoint: EndpointWrite, id?: string): Promise<EndpointTestResult> {
    const query = id === undefined ? "" : `?id=${encodeURIComponent(id)}`;
    return (await this.send("POST", `${PATH}/test${query}`, endpoint)).json() as Promise<EndpointTestResult>;
  }

  private async send(method: string, path: string, body?: unknown): Promise<Response> {
    const doFetch = this.options.fetch ?? globalThis.fetch.bind(globalThis);
    const response = await doFetch(this.options.baseUrl + path, {
      method,
      headers: {
        Accept: "application/json",
        ...this.options.headers?.(method),
        ...(body === undefined ? {} : { "Content-Type": "application/json" }),
      },
      credentials: "same-origin",
      ...(body === undefined ? {} : { body: JSON.stringify(body) }),
    });
    if (!response.ok) throw new ProblemError(await readProblem(response));
    return response;
  }
}
