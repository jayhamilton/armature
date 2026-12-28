# SPEC-INC-15: The assistant writes on the board

Status: **asked for by the owner on 2026-12-27.** The owner asked the assistant to change a Text gadget and "it did not
work at all", and named the case it must handle: describe what is on the board, and put the answer in the Text gadget.

## Goal and vision outcome

**Intent instead of navigation.** A person says what a gadget should say, and it says so.

## What was wrong

Reproduced with the default local model on 2026-12-27, one try each:

| Request | What happened |
| --- | --- |
| "Update the text gadget to say: ..." | A proposal that, once applied, had renamed the gadget and left its text alone, while the reply said the text was replaced |
| "Write a two sentence summary of this month's bill in the text gadget" | Answered in the chat only |
| "Shorten what the text gadget says" | Guessed a board address, and said the board does not exist |

1. No action for one gadget: only `compose_board`, which repeats the whole board.
2. Reading a board gave the gadgets' ids, types, and titles, not what they say or show.
3. The model was never told a gadget's fields, and a value for a field it made up was dropped in silence.
4. The backend reads the open board's `boardHref`; neither host sent it.
5. The proposal card said "Changes" and a title, not what changes.
6. Every message stood alone, so "put that in the gadget" had no "that".
7. The React host kept drawing a gadget as it first was when its settings changed elsewhere.

## Scope of 15a

1. A tool, `update_gadget`: the gadget by id, title, or type in words, and the new values by field.
2. `navigate_boards` gives each gadget's words and the data it shows.
3. Both hosts send the open board's address and the last six messages.
4. The card shows each changed field before and after.
5. The React host follows a gadget changed elsewhere.
6. The requests above, and more like them, in the tool selection evaluation.
7. In the chat, `update_gadget` is offered only for a message about writing, and a message that only adds, moves, or removes
   gadgets reads the board without their words and data. Other board changes are measured with the code from before as well.

## Out of scope

Chart and table data, videos, and where a gadget's data comes from: a person chooses those. A text that updates itself when
the board's data changes.

## Decisions taken

1. **Applied at once in the chat, with Undo** (asked for by the owner: "update the text gadget directly"). It is a board
   composition that is proposed and applied in one step, so the diff, the undo, and the checks are the ones there are.
   Changes to a board's shape still wait for Apply. See ADR-0038.
2. **An outside agent (MCP, A2A) only proposes,** as with `compose_board`: no person is watching with an Undo button.
3. **An unknown field is refused, with the fields there are,** so the model can try again instead of reporting a success.
4. **The assistant adds no pictures or embeds.** What it writes can repeat what a service's data told it to, and a picture's
   address is called as soon as it is shown.
5. **The conversation comes from the host,** limited to six messages of 2,000 characters on both sides. The server keeps none.

## Tests

`AgentToolsTest`, core's tests, `assistant-writes.spec.ts` in both hosts, and the evaluation with a model.
