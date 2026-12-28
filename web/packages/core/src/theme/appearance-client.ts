import { ProblemError, readProblem } from "../problem/problem.js";

/** A person's appearance as `GET /appearance/me` gives it (SPEC-INC-17). */
export interface AppearanceResource {
  readonly id: "me";
  readonly href: string;
  readonly "@type": "Appearance";
  /** The theme they chose; absent until they choose one. */
  readonly theme?: string;
  /** Every theme there is, the default first. */
  readonly themes: readonly string[];
}

export interface AppearanceClientOptions {
  /** Where the backend is; `""` behind the host's own proxy. */
  readonly baseUrl: string;
  /** Headers for a request, by method: the session's CSRF token on a change. */
  readonly headers?: (method: string) => Record<string, string>;
  readonly fetch?: typeof fetch;
}

/** Reads and sets the signed in person's theme (`/appearance/me`), so it follows them to every device. */
export class AppearanceClient {
  constructor(private readonly options: AppearanceClientOptions) {}

  async read(): Promise<AppearanceResource> {
    return (await (await this.request("GET")).json()) as AppearanceResource;
  }

  async save(theme: string): Promise<AppearanceResource> {
    return (await (await this.request("PUT", { theme })).json()) as AppearanceResource;
  }

  private async request(method: string, body?: unknown): Promise<Response> {
    const doFetch = this.options.fetch ?? globalThis.fetch.bind(globalThis);
    const response = await doFetch(`${this.options.baseUrl}/appearance/me`, {
      method,
      headers: {
        Accept: "application/json",
        ...(body === undefined ? {} : { "Content-Type": "application/json" }),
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
 * Brings a browser's theme and the person's saved one together once they are signed in (SPEC-INC-17): the saved one
 * wins; with none saved, the browser's own choice, if it made one, is saved for them. Gives the theme to show, or
 * undefined to keep the browser's. A failure (offline, an older backend) keeps the browser's: the theme is not worth
 * an error.
 */
export async function reconcileAppearance(client: AppearanceClient, browserChoice: string | undefined): Promise<string | undefined> {
  try {
    const saved = await client.read();
    if (saved.theme) return saved.theme;
    if (browserChoice) await client.save(browserChoice);
  } catch {
    // Keep the browser's theme.
  }
  return undefined;
}
