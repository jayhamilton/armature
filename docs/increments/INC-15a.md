# INC-15a: The assistant writes in a gadget

Spec: [`.work/specs/SPEC-INC-15.md`](../../.work/specs/SPEC-INC-15.md). Branch: `feat/assistant-edits-gadgets`.

## 1. Goal and vision link

**Intent instead of navigation.** The owner asked the assistant to change a Text gadget, and nothing useful happened. Now
*Describe what is on this board and put the answer in the text gadget* does that.

## 2. What was built

- **`update_gadget`,** a fifth tool: one gadget, named by id, title, or type in words, and new values by field. An unknown
  field is refused with the fields there are.
- **Offered only when the message is about writing.** A message that only adds, moves, or removes gadgets reads the board as
  short as before. With the tool and the longer reading always there, the default model did other changes less reliably.
- **At once, with Undo, in the chat.** An outside agent's change is still a proposal.
- **`navigate_boards` reads what gadgets say and show,** live data included, for up to six seconds a board.
- **Both hosts send the open board's address** (the backend always read it; neither sent it) and the last six messages.
- **The card shows each changed field before and after,** for proposals too.
- **A bug fixed in the React host:** a gadget kept its first settings on screen when they changed elsewhere, such as in
  another browser. Angular did not have it.
- **A second one, found while taking the guide's picture:** on a board taller than the screen, sending the assistant a message
  moved the whole React page up, with no way to scroll it back.

## 3. Diagrams changed

None. The composition sequence is the same, with propose and apply in one step.

## 4. Decisions

The spec's five decisions, and [ADR-0038](../adr/0038-the-assistant-writes-one-gadget-at-once.md), which amends ADR-0029: the
assistant may now change something before a person approves it. It adds no pictures or embeds, because its text can come from
a service's data and a picture's address is called when it is shown.

## 5. Evidence

- **With the default local model:** 18 of 18 runs of six such requests wrote to the gadget
  ([tool selection](../agent/tool-selection.md)). Three such requests, tried once each before, all left the text as it was.
- **Other board changes did not get worse:** 45 of 51 runs, and 39 of 51 with the code from before.
- `AgentToolsTest` with the real services: writing, undo, refusals, a locked out person, an outside agent, pictures.
- `assistant-writes.spec.ts` in both hosts: the board on screen changes by itself, and Undo puts the text back.
- `assistant-panel-scroll.spec.ts` in both hosts: it failed in React before the fix.

## 6. Not done and why

- **The words are not checked.** The model can write something that is wrong. The card and the help page say what changed and
  to read it.
- **The text does not follow the data.** It is written once.
- **Chart data, videos, and data sources** stay a person's choice.

## 7. Next part's entry criteria

The owner asked for a new look next.
