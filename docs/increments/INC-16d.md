# INC-16d: What the assistant changes is seen to arrive

Spec: [`.work/specs/SPEC-INC-16.md`](../../.work/specs/SPEC-INC-16.md). Branch: `feat/look-assistant`.

## 1. Goal and vision link

The assistant changes the board while a person watches the chat. The board now shows what it did, and where.

## 2. What was built

- **A gadget that is new or says something else lights up** around its edge for about two seconds, and is brought into view.
  New words in a Text gadget come line by line.
- **Gadgets that got another place move there,** when a proposed board is applied or undone.
- **The same for a change made elsewhere,** by another person or in another browser. A person's own change is not pointed out.
- **A plainer conversation:** what the person said is set apart, and the assistant's words stand on the panel itself.
- **The assistant's own chart and board summary pages** have Armature's colors, light and dark. They were purple in both, and
  now follow the app when it changes.

## 3. Diagrams changed

None.

## 4. Decisions

- **`whatChanged` in `@armature/core`** compares the board on screen with the newer one, so both hosts point out the same
  gadgets. Nothing about the assistant is needed for it, which is why another person's change is shown too.
- **The hosts tell every MCP App light or dark,** through the protocol's own host context, so another service's app can follow it.
- **With less motion asked for,** nothing moves and words are there at once. The edge still lights up, by fading.

## 5. Evidence

- The conformance suite in both hosts, with a new test in `motion.spec.ts`: a second browser sees a gadget glide to its new
  place, and only the added gadget lights up. `assistant-writes.spec.ts` checks the edge and that the words are whole afterwards.
- Unit tests for `whatChanged`.
- The two pages were looked at in light and dark. No test covers their colors.
- Every guide picture and the first screen's tour pictures were taken again.
- **A test from 16c was made more reliable.** It recorded for a fixed time that began before its clicks, and once ended before
  the gadget moved on a busy computer. It now records until the gadget has moved and stands still.

## 6. Not done and why

- **The assistant's panel keeps its width,** 480 pixels, where the mockup had 340. Its cards hold tables and charts, and the other
  panels share the width.
- **Changed data in a chart is not pointed out,** only changed settings and words. Data can change every few seconds.

## 7. Next part's entry criteria

None from the owner.
