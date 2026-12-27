# INC-11g: Angular keeps running apps and draws every change

Spec: [`.work/specs/SPEC-INC-11.md`](../../.work/specs/SPEC-INC-11.md). Branch: `inc/11g-angular-redraw`, on 11f.

## 1. Goal and vision link

A conformance job for 11f failed on Windows in two Angular tests that had passed before. Both failures were real
problems in the host, and the owner asked for them to be fixed. Serves **deliver anywhere**: the hosts behave alike,
on slow machines too.

## 2. What was built

- **An app gadget keeps running when the board refreshes.** Angular compared the board's rows, columns, and gadgets as
  objects, and every read returns new ones, so each refresh rebuilt every gadget. An app that sends a request when it
  opens sent it again. Gadgets are now tracked by id and rebuilt only when their data changed.
- **Changes are drawn when they arrive.** Three services called `ApplicationRef.tick()` after a change. In a zoneless
  app that draws nothing unless a view is already marked, so on a slow machine a change could wait for the next click
  or mouse move. `RedrawService` marks the root view and lets Angular's scheduler draw it.
- **An app whose frame moved works again, in both hosts.** A browser reloads a frame that moves in the page. Core now
  connects to the reloaded view; before, the app stayed blank until a refresh of the page.
- **Quick layout changes settle.** Kept gadgets could be left invisible or out of place by an animation that the next
  one interrupted. The interrupted one is now stopped and cleaned up.

## 3. Diagrams changed

None.

## 4. Decisions

- **Mark the root view, not each component.** The host's screens keep plain fields and set them in subscriptions.
  Signals in every screen would be better and is a larger change.
- **A changed gadget is rebuilt unless it says otherwise.** Only the MCP App gadget takes changes while running.

## 5. Evidence

- `mcp-apps.spec.ts`: a refresh leaves the app's page in place with no second request (failed before on Angular); an
  app whose frame moved answers again (failed before on both hosts).
- `layout.spec.ts`: layouts changed one after another leave every gadget in view.
- `redraw.service.spec.ts`: a plain field changed outside Angular's events is drawn.
- Add Row at 12 times slower: missed in 30 of 30 runs before, in 0 of 23 after, with no Angular errors.

## 6. Not done and why

- An app starts again when its gadget moves, to another column or within its own: browsers reload a moved frame.
- The Windows failure itself was not reproduced; the causes were found from the same symptoms on macOS.

## 7. Next part's entry criteria

The next increment is the owner's to choose.
