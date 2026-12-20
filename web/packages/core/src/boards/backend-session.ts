import { isProblem, readProblem } from "../problem/problem.js";
import type { Credentials } from "./board-api.js";

/**
 * What a host found when it looked for the board resources (INC-01d3):
 *
 * - `signed-in`: the backend answered with boards; sync runs.
 * - `signed-out`: the backend is there and asks the person to sign in (`authentication-required`).
 * - `offline`: the network is unreachable; try again when it is back.
 * - `standalone`: no backend answers for boards (a static host, or a dev server whose proxy finds
 *   nothing). The local copy is the only copy, as the plan's standalone mode says.
 */
export type BackendConnection = "signed-in" | "signed-out" | "offline" | "standalone";

/** Where a browser starts signing in through the backend for frontend (the OIDC client's registration id). */
export const SIGN_IN_PATH = "/oauth2/authorization/armature";

/**
 * Asks the board resources who is calling, with one cheap read. Only Armature's own
 * `authentication-required` problem means "sign in": any other answer that is not boards (a proxy's
 * error page, a 404 from a static host) means there is no backend to sync with.
 */
export async function connectTo(baseUrl: string, fetchImpl: typeof fetch = globalThis.fetch.bind(globalThis)): Promise<BackendConnection> {
  let response: Response;
  try {
    response = await fetchImpl(`${baseUrl}/board?limit=1`, { headers: { Accept: "application/json" }, credentials: "same-origin" });
  } catch {
    return "offline";
  }
  if (response.ok) {
    return "signed-in";
  }
  return isProblem(await readProblem(response), "authentication-required") ? "signed-out" : "standalone";
}

/**
 * The browser session's credentials: the session cookie travels by itself, and every request that
 * changes something carries the CSRF token the backend left in a readable cookie, as Spring
 * Security's single page application setting expects (`XSRF-TOKEN` read, `X-XSRF-TOKEN` sent).
 */
export function sessionCredentials(cookies: () => string, cookie = "XSRF-TOKEN", header = "X-XSRF-TOKEN"): Credentials {
  return {
    headers(method: string) {
      if (["GET", "HEAD", "OPTIONS"].includes(method.toUpperCase())) {
        return {};
      }
      const token = cookies()
        .split(";")
        .map((part) => part.trim().split("="))
        .find(([name]) => name === cookie)?.[1];
      return token ? { [header]: decodeURIComponent(token) } : {};
    },
  };
}
