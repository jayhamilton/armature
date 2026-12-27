import { hasLinkRelation } from "../capability/capability.js";
import { ProblemError, readProblem } from "../problem/problem.js";
import type { EndpointClient } from "./endpoints.js";
import type { GadgetDataClientOptions } from "./gadget-data.js";

/** What a dataset's data looks like, in the words `@armature/elements` uses for what each gadget draws. */
export type DatasetShape = "points" | "series" | "bubbles" | "rows" | "statistic";

/** What a person chooses about a dataset (INC-14b): where to read, and what to take from the answer. */
export interface DatasetDefinition {
  readonly name: string;
  readonly description: string;
  readonly endpoint: { readonly id: string };
  /** Added to the endpoint's address; starts with `/` or `?`, or is empty. */
  readonly path: string;
  /** A JSON Pointer to the part of the answer to use; empty for all of it. */
  readonly select: string;
  /** The members of each row; empty to keep rows as they come. */
  readonly columns: readonly { readonly name: string; readonly from: string }[];
  /** Counting or adding up instead of showing rows. */
  readonly summarize: { readonly measure: "count" | "sum"; readonly of?: string | null; readonly by?: string | null } | null;
  readonly shape: DatasetShape;
  readonly pollSeconds: number;
}

/** A dataset as `/dataset` answers it. `arm:configure` and `arm:remove` are there when the person may do so. */
export interface DatasetResource extends DatasetDefinition {
  readonly id: string;
  readonly href: string;
  readonly _links?: Readonly<Record<string, unknown>>;
}

export interface DatasetCatalog {
  readonly datasets: DatasetResource[];
  /** Whether the person may make one: the list offers `arm:create`. */
  readonly canCreate: boolean;
}

/** What a definition gives now: the start of the service's answer, and of what a gadget would get. */
export interface DatasetPreview {
  readonly milliseconds: number;
  readonly answer: unknown;
  readonly value: unknown;
  readonly shortened: boolean;
}

const PATH = "/dataset";
/** The most resources one answer may hold. */
const PAGE = 100;

/** Lists, makes, changes, and previews an organization's datasets. Every refusal is a {@link ProblemError}. */
export class DatasetClient {
  constructor(private readonly options: GadgetDataClientOptions) {}

  async catalog(): Promise<DatasetCatalog> {
    const datasets: DatasetResource[] = [];
    for (;;) {
      const response = await this.send("GET", `${PATH}?limit=${PAGE}&offset=${datasets.length}`);
      const page = (await response.json()) as DatasetResource[];
      datasets.push(...page);
      if (page.length < PAGE) return { datasets, canCreate: hasLinkRelation(response.headers.get("Link"), "arm:create") };
    }
  }

  async create(definition: DatasetDefinition): Promise<DatasetResource> {
    return (await this.send("POST", PATH, definition)).json() as Promise<DatasetResource>;
  }

  async update(id: string, definition: DatasetDefinition): Promise<DatasetResource> {
    const response = await this.send("PATCH", `${PATH}/${encodeURIComponent(id)}`, whole(definition), "application/merge-patch+json");
    return response.json() as Promise<DatasetResource>;
  }

  async remove(id: string): Promise<void> {
    await this.send("DELETE", `${PATH}/${encodeURIComponent(id)}`);
  }

  /** Reads what is described, without saving it. It needs no name or shape yet. */
  async preview(definition: Omit<DatasetDefinition, "name" | "description" | "shape">): Promise<DatasetPreview> {
    return (await this.send("POST", `${PATH}/preview`, definition)).json() as Promise<DatasetPreview>;
  }

  private async send(method: string, path: string, body?: unknown, type = "application/json"): Promise<Response> {
    const doFetch = this.options.fetch ?? globalThis.fetch.bind(globalThis);
    const response = await doFetch(this.options.baseUrl + path, {
      method,
      headers: {
        Accept: "application/json",
        ...this.options.headers?.(method),
        ...(body === undefined ? {} : { "Content-Type": type }),
      },
      credentials: "same-origin",
      ...(body === undefined ? {} : { body: JSON.stringify(body) }),
    });
    if (!response.ok) throw new ProblemError(await readProblem(response));
    return response;
  }
}

/** A merge patch keeps the members it does not name, so a summary names each of its own, as `null` when it has none. */
function whole(definition: DatasetDefinition): unknown {
  const { summarize } = definition;
  return summarize ? { ...definition, summarize: { of: null, by: null, ...summarize } } : definition;
}

/** What the data source picker of a gadget offers. */
export interface PickableSources {
  /** The datasets the gadget can show, by name. */
  readonly choices: readonly { readonly id: string; readonly name: string }[];
  /** What the picked one is called, even when it is not among the choices; `undefined` when it is gone. */
  readonly pickedName: string | undefined;
}

/**
 * The datasets a gadget can show, for its data source picker.
 *
 * @param picked the picker's value: a dataset's id, or an endpoint's id picked before there were datasets
 * @param shows  whether the gadget can show this shape (`showsShape` of `@armature/elements`)
 */
export async function pickableSources(
  sync: { datasets(): Pick<DatasetClient, "catalog">; endpoints(): Pick<EndpointClient, "catalog"> },
  picked: string | undefined,
  shows: (shape: DatasetShape) => boolean,
): Promise<PickableSources> {
  const { datasets } = await sync.datasets().catalog();
  const named = datasets.find(({ id }) => id === picked)?.name;
  const endpoint = async () => (await sync.endpoints().catalog()).endpoints.find(({ id }) => id === picked)?.name;
  return {
    choices: datasets.filter(({ shape }) => shows(shape)).map(({ id, name }) => ({ id, name })),
    pickedName: named ?? (picked === undefined ? undefined : await endpoint()),
  };
}
