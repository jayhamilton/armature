import type { Problem } from "../problem/problem.js";

/**
 * What *Ask the assistant* sends for a problem (SPEC-INC-03, 03d): the problem as the person saw it,
 * with its type and code, so the assistant can find the problem's help page with `search_help` and
 * say what to do next. Nothing from the person's board goes in; the request carries that already.
 */
export function explainProblemPrompt(problem: Problem, subject?: string): string {
  const lines = [`I got this problem${subject ? ` with ${subject}` : ""}: ${problem.title}.`];
  if (problem.detail) {
    lines.push(problem.detail);
  }
  lines.push(`Its type is ${problem.type}${problem.code ? ` and its code is ${problem.code}` : ""}.`);
  lines.push("What does it mean, and what can I do about it?");
  return lines.join("\n");
}
