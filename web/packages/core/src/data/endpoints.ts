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
  /** `arm:configure` and `arm:remove` are there when the person may do so. A capability's endpoint offers neither. */
  readonly _links?: Readonly<Record<string, unknown>>;
}

/** A host the organization's endpoints may be on. `arm:remove` is there when it can be taken back on screen. */
export interface ApprovedHostResource {
  readonly host: string;
  /** Allowed by whoever runs Armature, for every organization. */
  readonly configured: boolean;
  readonly _links?: Readonly<Record<string, unknown>>;
}

/** What a form sends to save or test an endpoint; the only place a credential's value appears. */
export type EndpointWrite = Omit<EndpointResource, "id" | "_links"> & { readonly credentialValue?: string };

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
const HOSTS = "/approvedHost";
/** The most resources one answer may hold. */
const PAGE = 100;

/** Lists, changes, and tests the endpoints gadgets can read (INC-14a), and approves the hosts they are on (INC-14c). Every refusal is a {@link ProblemError}. */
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

  /** A blank `credentialValue` keeps the saved one, as long as the address stays on the same service. */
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

  /** The hosts the organization's endpoints may be on. Refused to someone who may not define endpoints. */
  async hosts(): Promise<ApprovedHostResource[]> {
    const hosts: ApprovedHostResource[] = [];
    for (;;) {
      const page = (await (await this.send("GET", `${HOSTS}?limit=${PAGE}&offset=${hosts.length}`)).json()) as ApprovedHostResource[];
      hosts.push(...page);
      if (page.length < PAGE) return hosts;
    }
  }

  async approve(host: string): Promise<ApprovedHostResource> {
    return (await this.send("POST", HOSTS, { host })).json() as Promise<ApprovedHostResource>;
  }

  /** Takes an approval back: endpoints on the host stay, but are not read. */
  async withdraw(host: string): Promise<void> {
    await this.send("DELETE", `${HOSTS}/${encodeURIComponent(host)}`);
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
