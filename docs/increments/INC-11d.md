# INC-11d: Archive and discard ask first

Spec: [`.work/specs/SPEC-INC-11.md`](../../.work/specs/SPEC-INC-11.md). Branch: `inc/11d-confirm-archive`.

## 1. Goal and vision link

An archived board cannot be brought back, yet one click archived it. The owner asked for a confirmation step.
Serves **consolidation**: a shared board is safe from a slip.

## 2. What was built

**Archive board** and **Discard draft** open the confirmation dialog the hosts already had, naming the board. Core's
`BoardCommand.confirm` holds the question, so both hosts ask the same one. If another board has taken the place of the
one asked about, confirming does nothing. The dialog's text now follows the theme, so it can be read in dark mode.

## 3. Diagrams changed

None.

## 4. Decisions

Publish, lock, and unlock do not ask: lock and unlock undo each other, and a published board can still be changed.

## 5. Evidence

`links.spec.ts` on both hosts (cancel, then confirm, for each command) and `board-commands.test.ts` in core.

## 6. Not done and why

The guard for a board replaced while the question is open has no test of its own.

## 7. Next part's entry criteria

The next increment is the owner's to choose.
