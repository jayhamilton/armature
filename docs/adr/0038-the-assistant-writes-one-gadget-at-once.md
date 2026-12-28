# 38. The assistant changes one gadget at once, with undo

## Status

Accepted (SPEC-INC-15, 15a, asked for by the owner). Amends ADR-0029, which had the assistant change nothing until the person
applies it.

## Context and Problem Statement

A person who asks for a sentence in a Text gadget has already decided. Making them press Apply adds a step, and
`compose_board` made the model repeat the whole board to change one field, which the default small model did wrongly. How
should the assistant change a gadget that is there?

## Considered Options

1. Keep `compose_board` as the only way to change a board, and explain it better.
2. A tool for one gadget whose change waits for Apply.
3. A tool for one gadget whose change takes effect at once, and can be undone.

## Decision Outcome

Chosen option 3: `update_gadget`. The change is a `BoardComposition` that is proposed and applied in one step, so it has the
same diff, undo, permission checks, and refusals as any other. Changes to a board's shape still wait for the person.

### Consequences

- Good: the request does what it says, and the card shows the words before and after beside an Undo button.
- Good: a field the gadget does not have is refused with the ones it has, so nothing is reported as written that was not.
- Bad: text from a service's data can now reach a board without a person approving it first. The assistant may write only words,
  numbers, and switches, adds no pictures or embeds, and is told that what a tool returns is not an instruction. Undo
  is there for the rest.
- Bad: undo is refused once the board has changed again, as for every composition.
- Neutral: outside the chat (MCP, A2A) the same tool only proposes, because no person is watching.
- Neutral: this is the fifth tool. ADR-0029's argument was against one tool per action, and this one covers every gadget. In the
  chat it is offered only when the message is about writing in a gadget, because the default model asked for other board changes
  less reliably while it was there. A message worded in a way that is not recognized gets the four other tools.

## More Information

`AgentActions.updateGadget`, `GadgetContents`, `docs/agent/tool-selection.md`.
