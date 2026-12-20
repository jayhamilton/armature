import type { FieldProblem, Problem } from "./problem.js";

/** Something the person can do about a problem: a link the problem offered, with a label to show. */
export interface ProblemAction {
  readonly relation: string;
  readonly label: string;
  readonly href: string;
}

/** What a host draws for a problem: the same for every host, so only the drawing differs. */
export interface PresentedProblem {
  readonly title: string;
  readonly detail?: string;
  readonly fieldErrors: readonly FieldProblem[];
  readonly actions: readonly ProblemAction[];
  /** For support: the stable code, when the problem has one. */
  readonly code?: string;
}

/**
 * Labels for the link relations a problem can carry. A relation not listed here is still offered,
 * labelled with its own name, so a new remediation link from the server shows up without a client
 * change (No assumptions).
 */
const ACTION_LABELS: Readonly<Record<string, string>> = {
  help: "Read about this",
  current: "Load the current version",
};

/**
 * The framework free half of the plan's `ErrorPresenter`: turns a problem into what to show and what
 * the person can do. Hosts render the result (INC-01d2, INC-01d3). The actions come from the
 * problem's links, never from its status code, so a new remedy needs no client change.
 */
export function presentProblem(problem: Problem): PresentedProblem {
  const actions = Object.entries(problem._links ?? {}).map(([relation, link]) => ({
    relation,
    label: ACTION_LABELS[relation] ?? relation,
    href: link.href,
  }));
  return {
    title: problem.title,
    ...(problem.detail === undefined ? {} : { detail: problem.detail }),
    fieldErrors: problem.errors ?? [],
    // The remedy comes before the help page, so the first action is the one to take.
    actions: [...actions.filter((action) => action.relation !== "help"), ...actions.filter((action) => action.relation === "help")],
    ...(problem.code === undefined ? {} : { code: problem.code }),
  };
}
