import type { AnyStateMachine, AnyStateNode } from "xstate";

/**
 * A PlantUML state diagram written from an XState machine's own definition, so the diagram cannot
 * drift from the code (ADR-0013). Nested states become composite states; guards are shown in brackets.
 */
export function machineDiagram(machine: AnyStateMachine, name: string, title: string, note: string): string {
  const lines = [
    `@startuml ${name}`,
    `' Generated from ${title} by its diagram test; do not edit by hand.`,
    `' ${note}`,
    "!pragma layout smetana",
    "hide empty description",
    "",
    `title ${title}`,
    "",
  ];
  writeNode(machine.root, lines, "");
  return lines.join("\n") + "\n@enduml\n";
}

function writeNode(node: AnyStateNode, lines: string[], indent: string): void {
  const children = Object.values(node.states) as AnyStateNode[];
  if (node.parent) {
    if (children.length > 0) {
      lines.push(`${indent}state ${node.key} {`);
    }
  }
  const inner = node.parent && children.length > 0 ? indent + "  " : indent;
  if (node.initial?.target?.length) {
    lines.push(`${inner}[*] --> ${node.initial.target[0]!.key}`);
  }
  for (const child of children) {
    writeNode(child, lines, inner);
  }
  for (const child of children) {
    for (const [event, definitions] of child.transitions) {
      for (const definition of definitions) {
        for (const target of definition.target ?? []) {
          lines.push(`${inner}${child.key} --> ${target.key} : ${event}${guardOf(definition.guard)}`);
        }
      }
    }
    for (const definition of child.always ?? []) {
      for (const target of definition.target ?? []) {
        lines.push(`${inner}${child.key} --> ${target.key} : always${guardOf(definition.guard)}`);
      }
    }
  }
  if (node.parent && children.length > 0) {
    lines.push(`${indent}}`);
  }
}

function guardOf(guard: unknown): string {
  if (!guard) return "";
  const name = typeof guard === "string" ? guard : (guard as { type?: string }).type;
  return name ? ` [${name}]` : "";
}
