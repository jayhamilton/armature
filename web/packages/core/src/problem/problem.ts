/**
 * RFC 9457 problem details as Armature sends them (ADR-0019): every error the API returns has this
 * shape, and its `type` names a help page.
 */

/** Where problem types are identified, whoever runs Armature (the backend's `ProblemType.TYPE_BASE`). */
export const PROBLEM_TYPE_BASE = "https://jayhamilton.github.io/armature/problems/";

/** One entry of a problem's `errors`: what is wrong, and where, as a JSON Pointer. */
export interface FieldProblem {
  readonly pointer: string;
  readonly detail: string;
}

export interface Problem {
  readonly type: string;
  readonly title: string;
  readonly status: number;
  readonly detail?: string;
  readonly instance?: string;
  /** A stable code for logs and support, such as `ARM-BOARD-412-VERSION-CONFLICT`. */
  readonly code?: string;
  readonly errors?: readonly FieldProblem[];
  /** HAL links that help: always `help`, and for some problems `current`. */
  readonly _links?: Readonly<Record<string, { readonly href: string }>>;
}

/** A problem the API answered with, thrown by the API client so callers handle one kind of error. */
export class ProblemError extends Error {
  constructor(readonly problem: Problem) {
    super(problem.detail ?? problem.title);
    this.name = "ProblemError";
  }

  /** True when the problem's type is `<PROBLEM_TYPE_BASE><slug>`, for example `board-version-conflict`. */
  is(slug: string): boolean {
    return isProblem(this.problem, slug);
  }
}

export function isProblem(problem: Problem, slug: string): boolean {
  return problem.type === PROBLEM_TYPE_BASE + slug;
}

/**
 * Reads an error response as a problem. A response that is not `application/problem+json` (a proxy's
 * error page, say) becomes an `internal-error` shaped problem with its status, so callers never handle
 * two shapes.
 */
export async function readProblem(response: Response): Promise<Problem> {
  const contentType = response.headers.get("Content-Type") ?? "";
  if (contentType.includes("application/problem+json")) {
    try {
      return (await response.json()) as Problem;
    } catch {
      // Fall through: a problem that does not parse is reported as an internal error.
    }
  }
  return {
    type: PROBLEM_TYPE_BASE + "internal-error",
    title: "Something went wrong on our side",
    status: response.status,
    detail: `The server answered ${response.status} ${response.statusText} without a problem description.`,
  };
}
