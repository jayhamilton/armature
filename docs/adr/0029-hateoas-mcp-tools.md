# 29. The assistant navigates links and proposes whole boards: three tools, not one per action

## Status

Accepted (SPEC-INC-03, 03b, taken under ADR-0025). Builds on ADR-0004 and ADR-0028. Amended by ADR-0038: one gadget's
settings change at once. Extended by ADR-0042: `navigate_boards` also reads the capabilities.

## Context and Problem Statement

Until INC-03 the assistant had seven tools, one per thing a person might do (`list_boards`,
`add_gadget`, `move_gadget`, `remove_gadget`, `add_row`, `change_row_layout`, `show_board_summary`).
None of them acted on the server: they returned intents for the browser to resolve. Every new action
meant a new tool, a small model had more tools to confuse, and a cap of one change per message was
needed to stop it calling tools nobody asked for. Now that boards live on the server with links that
say what each person may do (INC-01, INC-02), how should the assistant's tools be shaped?

## Considered Options

1. Keep one tool per action, each calling `BoardService`.
2. Generic HTTP tools (`get`, `post`, `patch` on any href).
3. Hypermedia navigation plus one composing tool: `navigate_boards` follows hrefs and reports the links
   the person may follow, `compose_board` proposes a whole board as a `BoardComposition`, and
   `search_help` reads the help catalog.

## Decision Outcome

Chosen option 3, the pattern in "HATEOAS as the Cure for MCP Tool Bloat": the model discovers what it
may do from links instead of from a tool per action, and a single proposal replaces a chain of edits.

### Consequences

- Good: three tools instead of seven, and no new tool for a new board action: a rule removed on the
  server is an option removed for the assistant, because the links say so.
- Good: every tool acts as the signed in person through the same services and `AccessPolicy` a
  person's client uses (`ActingAs`), and a board only changes when the person applies the proposal.
- Good: one request can build a whole board, which the intent tools could not do in one message.
- Bad: the model must read a board before reshaping it and repeat what stays, which costs tokens; the
  tool selection evaluation (`docs/agent/tool-selection.md`) measures whether the trade pays off.
- Neutral: option 2 was not chosen because a model calling raw HTTP has to know methods, bodies, and
  `If-Match`; the composition resource gives it one safe, reviewable way to change things.

## More Information

`AgentTools`, `BoardCompositionService`, `docs/agent/tool-selection.md`, SPEC-INC-03 decisions 13 to 17.
