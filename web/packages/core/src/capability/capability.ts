import { ProblemError, readProblem } from "../problem/problem.js";

/**
 * A capability as `GET /capability/{id}` answers it (SPEC-INC-06, 06a): who publishes it, its state, how
 * many of each contribution it has, and one link per lifecycle step its state allows now.
 */
export interface CapabilityResource {
  readonly id: string;
  readonly href: string;
  readonly "@type": "Capability";
  readonly publisher: string;
  readonly version: string;
  readonly displayName: string;
  readonly description?: string;
  readonly state: "REGISTERED" | "INACTIVE" | "ACTIVATING" | "ACTIVE" | "FAILED" | "DISABLED";
  readonly failure?: { readonly type: string; readonly title: string; readonly detail?: string };
  readonly activationEvents?: readonly string[];
  readonly capabilityDependencies?: readonly string[];
  readonly contributes: Readonly<Record<string, number>>;
  readonly manifest?: unknown;
  readonly registeredAt?: string;
  readonly lastUpdate?: string;
  readonly _links?: Readonly<Record<string, unknown>>;
}

/**
 * A gadget type as `GET /gadgetType` lists it (06b): a built in type, or one a capability contributes. A
 * contributed type has its own `type` name and `capability`; `componentType` names the element that draws
 * it, and `dataSource` is what a new gadget of the type reads.
 */
export interface GadgetTypeResource {
  readonly id: string;
  readonly href: string;
  readonly "@type": "GadgetType";
  readonly componentType: string;
  readonly type?: string;
  readonly capability?: string;
  readonly title: string;
  readonly subtitle?: string;
  readonly description?: string;
  readonly icon?: string;
  readonly helpTopic?: string;
  readonly dataSource?: unknown;
  readonly [key: string]: unknown;
}

/** A command a gadget offers now (06c): the `arm:command` link's address, the command's name, and its title. */
export interface CommandLink {
  readonly href: string;
  readonly name: string;
  readonly title: string;
}

/** What running a command answered: its status and the resource the capability's service made, if any. */
export interface CommandResult {
  readonly "@type": "CommandResult";
  readonly command: string;
  readonly title: string;
  readonly status: number;
  readonly resource?: unknown;
}

/**
 * A capability's settings as `GET /capability/{id}/configuration` answers them (06c): each declared setting
 * in the dynamic form's property shape with its value now, and the values by key.
 */
export interface CapabilityConfiguration {
  readonly "@type": "CapabilityConfiguration";
  readonly capability: { readonly id: string; readonly href: string };
  readonly title: string;
  readonly properties: readonly { readonly key: string; readonly value?: unknown; readonly [field: string]: unknown }[];
  readonly values: Readonly<Record<string, unknown>>;
}

/** The lifecycle steps a capability's links may offer; the host shows only the ones present. */
export const LIFECYCLE_RELATIONS = ["arm:activate", "arm:retry", "arm:disable", "arm:enable"] as const;
export type LifecycleRelation = (typeof LIFECYCLE_RELATIONS)[number];

/**
 * The commands a resource offers now, from its `arm:command` links: none when it has none. Never decided
 * from anything but the links (ADR-0004), so a gadget's menu changes when what it shows changes.
 */
export function commandsOf(resource: { readonly _links?: Readonly<Record<string, unknown>> } | undefined): CommandLink[] {
  const links = resource?._links?.["arm:command"];
  const all = Array.isArray(links) ? links : links === undefined ? [] : [links];
  return all
    .map((link) => link as Partial<CommandLink>)
    .filter((link): link is CommandLink => typeof link.href === "string" && typeof link.name === "string")
    .map((link) => ({ href: link.href, name: link.name, title: typeof link.title === "string" ? link.title : link.name }));
}

/**
 * One line on how running a command went, the same in every host: done (with the id of what the
 * capability's service made, when it says), or why it did not work.
 */
export function commandOutcome(command: CommandLink, outcome: { readonly result: CommandResult } | { readonly error: unknown }): string {
  if ("result" in outcome) {
    const id = (outcome.result.resource as { id?: unknown } | undefined)?.id;
    return typeof id === "string" || typeof id === "number" ? `${command.title}: done (${id})` : `${command.title}: done`;
  }
  const error = outcome.error;
  return error instanceof ProblemError ? `${command.title} did not work: ${error.problem.title}` : `${command.title} did not work.`;
}

/** The words on a lifecycle step's button, the same in every host. */
const STEP_LABELS: Readonly<Record<LifecycleRelation, string>> = {
  "arm:activate": "Activate",
  "arm:retry": "Retry",
  "arm:disable": "Disable",
  "arm:enable": "Enable",
};

/**
 * The lifecycle steps the capability allows now: each with a short `label` for its button and its link's
 * `title`, which says what it does.
 */
export function lifecycleSteps(capability: CapabilityResource): { relation: LifecycleRelation; label: string; title: string }[] {
  return LIFECYCLE_RELATIONS.filter((relation) => linkOf(capability._links, relation) !== undefined).map((relation) => ({
    relation,
    label: STEP_LABELS[relation],
    title: linkOf(capability._links, relation)?.title ?? STEP_LABELS[relation],
  }));
}

/** How each contribution point reads in a summary, one and many. */
const POINT_WORDS: Readonly<Record<string, readonly [string, string]>> = {
  endpoints: ["endpoint", "endpoints"],
  dataSources: ["data view", "data views"],
  gadgets: ["gadget type", "gadget types"],
  commands: ["command", "commands"],
  configuration: ["setting", "settings"],
  help: ["help page", "help pages"],
  skills: ["assistant skill", "assistant skills"],
};

/** What the capability adds, in a few words (`1 gadget type, 1 command, 2 help pages`); menus are left out. */
export function contributionSummary(capability: CapabilityResource): string {
  const parts = Object.entries(POINT_WORDS)
    .map(([point, [one, many]]) => {
      const count = capability.contributes[point] ?? 0;
      return count === 0 ? undefined : `${count} ${count === 1 ? one : many}`;
    })
    .filter((part): part is string => part !== undefined);
  return parts.length === 0 ? "nothing yet" : parts.join(", ");
}

/**
 * The merge patch that takes the settings from what the server has to what the form shows: only the keys
 * whose value changed, each as its setting's type (a form gives text for a number).
 */
export function settingsChanges(configuration: CapabilityConfiguration, shown: Readonly<Record<string, unknown>>): Record<string, unknown> {
  const changes: Record<string, unknown> = {};
  for (const property of configuration.properties) {
    if (!(property.key in shown) || property["controlType"] === "section") continue;
    const type = (property["schema"] as { type?: string } | undefined)?.type;
    const raw = shown[property.key];
    const value = type === "number" && typeof raw === "string" && raw.trim() !== "" && !Number.isNaN(Number(raw))
      ? Number(raw)
      : type === "boolean" && typeof raw === "string"
        ? raw === "true"
        : raw;
    if (JSON.stringify(value) !== JSON.stringify(configuration.values[property.key])) changes[property.key] = value;
  }
  return changes;
}

/** Whether the capability may be removed now (`arm:unregister`). */
export function canUnregister(capability: CapabilityResource): boolean {
  return linkOf(capability._links, "arm:unregister") !== undefined;
}

/** Whether the capability has settings the person may read and change (`arm:configuration`). */
export function canConfigure(capability: CapabilityResource): boolean {
  return linkOf(capability._links, "arm:configuration") !== undefined;
}

/** Whether a gadget type was contributed by a capability, rather than built in. */
export function isContributed(type: GadgetTypeResource): boolean {
  return typeof type.capability === "string" && type.capability !== "";
}

export interface CapabilityClientOptions {
  /** Where the backend is; `""` behind the host's own proxy. */
  readonly baseUrl: string;
  /** Headers for a request, by method: the session's CSRF token on a change. */
  readonly headers?: (method: string) => Record<string, string>;
  readonly fetch?: typeof fetch;
}

/**
 * Reads what capabilities contribute and acts on them as the signed in person: the gadget types for the
 * library, a gadget's commands, contributed help, and (for a capability administrator) the capabilities
 * themselves, their lifecycle links, and their settings.
 *
 * @throws ProblemError for a refusal, such as `command-not-offered`, `command-failed`, or `not-permitted`
 */
export class CapabilityClient {
  constructor(private readonly options: CapabilityClientOptions) {}

  /** Every gadget type, built in and contributed. */
  async gadgetTypes(): Promise<GadgetTypeResource[]> {
    return this.send<GadgetTypeResource[]>("GET", "/gadgetType");
  }

  /** Only the gadget types live capabilities contribute now. */
  async contributedTypes(): Promise<GadgetTypeResource[]> {
    return (await this.gadgetTypes()).filter(isContributed);
  }

  /** Runs a command through the gadget's own `arm:command` link. */
  async run(command: CommandLink): Promise<CommandResult> {
    return this.send<CommandResult>("POST", command.href);
  }

  /**
   * A contributed help page's markdown, by the topic a contributed gadget type names
   * (`capabilities/<capability>-<page>`); `undefined` when there is no such page now.
   */
  async help(topic: string): Promise<string | undefined> {
    const doFetch = this.options.fetch ?? globalThis.fetch.bind(globalThis);
    const response = await doFetch(`${this.options.baseUrl}/help/${topic}`, {
      headers: { Accept: "text/markdown", ...this.options.headers?.("GET") },
      credentials: "same-origin",
    });
    if (response.status === 404) return undefined;
    if (!response.ok) throw new ProblemError(await readProblem(response));
    return response.text();
  }

  /** Every capability the person may see. */
  async list(): Promise<CapabilityResource[]> {
    return this.send<CapabilityResource[]>("GET", "/capability");
  }

  /**
   * Every capability the person may see, and whether they may register one: the list carries the `arm:register`
   * relation in its `Link` header (RFC 8288) only for someone who may (SPEC-INC-10, 10c). A host shows its Register
   * form from that, never from a role.
   */
  async catalog(): Promise<{ capabilities: CapabilityResource[]; canRegister: boolean }> {
    const response = await this.fetchFrom("GET", "/capability");
    return {
      capabilities: (await response.json()) as CapabilityResource[],
      canRegister: hasLinkRelation(response.headers.get("Link"), "arm:register"),
    };
  }

  /** Registers a manifest; the new capability starts `REGISTERED`. */
  async register(manifest: unknown): Promise<CapabilityResource> {
    return this.send<CapabilityResource>("POST", "/capability", manifest);
  }

  /** Takes a lifecycle step through the capability's own link for it. */
  async follow(capability: CapabilityResource, relation: LifecycleRelation): Promise<CapabilityResource> {
    const href = linkOf(capability._links, relation)?.href;
    if (!href) throw new Error(`The capability '${capability.id}' offers no ${relation} now.`);
    return this.send<CapabilityResource>("POST", href);
  }

  /** Removes the capability through its `arm:unregister` link. */
  async unregister(capability: CapabilityResource): Promise<void> {
    const href = linkOf(capability._links, "arm:unregister")?.href;
    if (!href) throw new Error(`The capability '${capability.id}' cannot be removed now.`);
    await this.send<void>("DELETE", href);
  }

  /** The capability's settings, each with its value now (its default when nobody changed it). */
  async configuration(capability: CapabilityResource): Promise<CapabilityConfiguration> {
    return this.send<CapabilityConfiguration>("GET", this.configurationHref(capability));
  }

  /**
   * Changes some of the capability's settings, a merge patch of values by key (`null` returns a setting to
   * its default); answers all of them as they are now.
   */
  async configure(capability: CapabilityResource, changes: Record<string, unknown>): Promise<CapabilityConfiguration> {
    return this.send<CapabilityConfiguration>("PATCH", this.configurationHref(capability), changes);
  }

  private configurationHref(capability: CapabilityResource): string {
    const href = linkOf(capability._links, "arm:configuration")?.href;
    if (!href) throw new Error(`The capability '${capability.id}' has no settings.`);
    return href;
  }

  private async send<T>(method: string, href: string, body?: unknown): Promise<T> {
    const response = await this.fetchFrom(method, href, body);
    if (response.status === 204) return undefined as T;
    return (await response.json()) as T;
  }

  /** The answer to one request, or a {@link ProblemError} when it is not a success. */
  private async fetchFrom(method: string, href: string, body?: unknown): Promise<Response> {
    const doFetch = this.options.fetch ?? globalThis.fetch.bind(globalThis);
    const response = await doFetch(`${this.options.baseUrl}${href}`, {
      method,
      headers: {
        Accept: "application/json",
        ...(body === undefined ? {} : { "Content-Type": method === "PATCH" ? "application/merge-patch+json" : "application/json" }),
        ...this.options.headers?.(method),
      },
      ...(body === undefined ? {} : { body: JSON.stringify(body) }),
      credentials: "same-origin",
    });
    if (!response.ok) throw new ProblemError(await readProblem(response));
    return response;
  }
}

/**
 * Whether an RFC 8288 `Link` header holds a link with this relation, such as
 * `</capability>; rel="arm:register"; title="Register a capability"`.
 */
export function hasLinkRelation(header: string | null | undefined, relation: string): boolean {
  if (!header) return false;
  return header.split(/,(?=\s*<)/).some((link) =>
    link.split(";").slice(1).some((parameter) => {
      const [name, value] = parameter.split("=", 2).map((part) => part.trim());
      return name?.toLowerCase() === "rel" && (value ?? "").replace(/^"|"$/g, "").split(/\s+/).includes(relation);
    }),
  );
}

function linkOf(links: Readonly<Record<string, unknown>> | undefined, relation: string): { href?: string; title?: string } | undefined {
  const link = links?.[relation] as { href?: string; title?: string } | undefined;
  return typeof link?.href === "string" ? link : undefined;
}
