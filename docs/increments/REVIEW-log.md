# Review log

A running record of the feature by feature review that started on 2026-12-28, after INC-16. Each entry says what was
checked, what was changed (with its pull request), and what was found but left alone. Changes are small, one per pull
request, and merge on green checks as [ADR-0025](../adr/0025-increments-proceed-without-approval.md) allows. Items the
owner is handling in the owner's own sessions, and the pre-release steps in [INC-10f](INC-10f.md), are not touched here.

Branches are named `review/<short-name>`. There is no spec per change; the entry below is its record.

## How each area is checked

1. Run its tests (backend `./mvnw -q test -DexcludedGroups=live-model,tool-eval,postgres`, `web/packages/core` and
   `web/packages/elements` `npm test`, the React build; the Angular tests and the conformance suite run in CI).
2. Read its code, help topics, and OpenAPI description side by side, looking for bugs, gaps between the React and Angular
   hosts, rough edges, and docs that say something the code does not do.
3. Fix one small, clear thing at a time. A change to how a feature should behave is a product decision for the owner,
   so it is written down here instead.

## Baseline (2026-12-28, main at PR 104)

- Backend: 566 tests pass. Web core: 190. Web elements: 28. The React host builds. Every check on main is green.
- Every problem type has a help page and the other way round (already guarded by `ProblemCatalogTest`).

## Entries

### 1. Board streams end when the server stops

- **Checked:** event streams (`/eventStream`), how the server shuts down.
- **Found:** every backend test run ended with Surefire killing its JVM 30 seconds after the tests had finished. The web
  server's graceful shutdown waits for requests still in progress, and an open board stream is one, so the server waited
  out the whole shutdown timeout. A deployed server does the same while any browser has a board open.
- **Changed:** `EventStreamController` keeps the streams it has open and ends them all when the application context
  closes, which Spring announces before graceful shutdown begins. Browsers reconnect with `Last-Event-ID` by themselves.
  New test: `EventStreamTest.shuttingDownEndsOpenStreamsSoTheServerDoesNotWaitForThem`.
- **Not fixed:** the test run still waits once. The demo's own MCP client keeps a stream open to the demo status map
  server in the same application, and closing that server early blocked in a trial. That is demo only, and left for a
  later entry.

### 2. A bad query names the parameter it came from

- **Checked:** TMF 630 queries on `/board` (`fields`, `sort`, filters, `offset`, `limit`) with bad values, against a
  running backend; PATCH with and without `If-Match`, stale ETags, read only attributes, bad JSON Patch operations.
  All but one answered as the conformance page says.
- **Found:** `sort=titel` and `fields=colour` named the attribute as the parameter (`Query parameter 'titel'`, pointer
  `/query/titel`). The `invalid-query` help page and `InvalidQueryException` both say the pointer names the parameter.
- **Changed:** `QueryEngine` checks `fields`, `sort`, and each filter separately and names the parameter: `/query/sort`,
  `/query/fields`, or the filter's own name. `BoardApiTest.aBadQueryParameterIsInvalidQuery` covers all three.
- **Not fixed (a product decision):** a dotted path into a plain value (`title.foo=x`, `title.like=x`) is not refused;
  it matches nothing and answers an empty list, where an unknown top level attribute is `invalid-query`. Refusing it
  needs the nested attributes of every resource, and it would also refuse operators that are not supported today
  (TMF 630 also lists `.eq` and `.regex`), so it is a choice about which operators to offer.

### 3. The agent protocols page says what is built

- **Checked:** the assistant's tools, the MCP and A2A servers, and the docs that describe them, against the code and a
  running backend's agent card.
- **Found:** `backend/AGENTIC_PROTOCOLS.md` was still the INC-00a working log: placeholder tools, an MCP server with no
  tools, AG-UI undecided (INC-11f noted this). The backend README said the assistant has four tools; `update_gadget`
  (INC-15a) is the fifth.
- **Changed:** `AGENTIC_PROTOCOLS.md` now states what is built for MCP, A2A, and AG-UI and where, with links to the ADRs
  and reports. The README lists `update_gadget`.

### 4. Links in a gadget's help open the guides site

- **Checked:** every relative link in the repository's Markdown (a small script); the help panel in both hosts.
- **Found:** eight gadget help pages link to `../tasks/connect-a-gadget-to-data.md`. That works on the guides site, but
  the hosts copy the pages into their own assets and draw them in the help panel, where the link pointed at a page the
  app does not have. Any link in the panel, `https://undraw.co` on the Illustration page too, also replaced the app in
  its own tab.
- **Changed:** core's `helpPanelLinks` points a relative page link at the guides site (`environment.helpUrl`, with
  `.md` dropped, as Docusaurus serves it) and opens every link to another page in a new tab. Both help panels use it for
  built in pages. Unit tests in core, and a conformance test in `help.spec.ts` for both hosts.
- **Not changed:** a contributed gadget type's help comes from the server and is shown as it is; its links are its
  publisher's.

### 5. The Angular build's own warnings, and a stylesheet that was not there

- **Checked:** the Angular host's production build output (`npx ng build`).
- **Found:** the Add and Update buttons on the Boards and Endpoints tabs put their icon in an `@if` with text beside it,
  so Material could not place the icon in the button's icon slot (NG8011, four warnings). `TabEndpointsComponent`
  imported `MatHint` and never used it (NG8113). `index.html` linked `styles.css` by hand; the builder adds the hashed
  stylesheet itself, so every built page also asked for `styles.css` and got a 404.
- **Changed:** the icon and label follow `editMode` without an `@if`; the unused import and the hand written link are
  gone. The build now warns only about budgets and two CommonJS modules inside the MCP SDK.
- **Not changed:** the size budgets (2.29 MB initial bundle against 500 kB, three component stylesheets over 3 kB).
  Raising them or splitting the bundle is a choice about the budget, not a bug.

### 6. Every module has its canvas

- **Checked:** `docs/architecture/modules`, which `ModuleDocumentationTest` writes, against what is committed.
- **Found:** eight modules added since INC-06 (`a2a`, `a2aclient`, `audit`, `capability`, `channel`, `hub`, `mcpclient`,
  `model`) had their diagram committed but not their canvas (`module-<name>.adoc`: base package, components, events).
  INC-06a noted the first of them; the test that writes them now runs locally.
- **Changed:** the eight canvases are committed, as the test writes them, and `check-svg.sh` (the Docs workflow) fails
  when a module diagram has no canvas beside it, so a new module cannot leave its canvas out again.

## Open after the first pass (2026-12-28)

Found during the review and left alone, each for the reason given. A later pass starts here.

**Waiting on other work**

- **The issuer's pages after a device sign in.** Done in entry 10.

**Product decisions for the owner**

- **Chart settings that do nothing:** made to work (entries 7 to 9).
- **Filter operators:** a dotted path into a plain value (`title.foo=x`) matches nothing instead of being refused
  (entry 2). Refusing it means choosing which operators to offer. On hold by the owner (2026-12-28) until the choice
  is clearer.
- **No sharing screen:** a board offers `arm:share`, and the guide says sharing is done through the API. Showing it in
  the hosts is a new screen. Built at the owner's ask (entry 12).
- **Build budgets:** raised (entry 11).

**Not covered by a test, and not testable here**

- **The guard on a confirmation** (INC-11d): confirming Archive or Discard after another board has taken the place of
  the one asked about does nothing. A conformance test needs the fake board server to remove a board elsewhere, and
  this environment has no browser to run the suite, so it was not written blind.
- **Two React lint warnings** (`oxlint`, not run in CI) were read and are not bugs: `Date.now` in a click handler, and a
  ref kept current during render.

### 7. Gradient Fill works

- **Decided by the owner (2026-12-28):** make Gradient Fill, Show Data Labels, and Show Timeline work, one at a time.
- **Changed:** with Gradient Fill on, a bar fades from full color at the top toward its foot, and a pie slice is paler at
  the middle and full at its edge. An area chart's fill fades toward the foot with it on, and is one flat tint with it
  off; before, it always faded. So that a new area chart keeps the look of INC-16b, the gadget library now starts it
  with Gradient Fill on (all four `library*.json`, and the backend's copy, made from React's at build). Unit tests in
  `chart-config.test.ts`; the three help pages say what the setting does.
- **Note:** an area chart placed before this change with Gradient Fill off now has a flat fill. Ticking the setting
  brings the fade back.

### 8. Show Data Labels works

- **Changed:** with Show Data Labels on, a bar chart writes each bar's value at its end, above a bar that rises and below
  one that falls, short for large numbers as on the axis, with room kept above the tallest bar. INC-04e had left this
  for a Chart.js plugin that needed a dependency policy row; a plugin of Armature's own, a few lines in
  `@armature/elements` (`value-labels.ts`), does it instead. Unit tests in `value-labels.test.ts`.

### 9. Show Timeline works

- **Changed:** a line or area chart with eight or more points along the X axis shows a strip under it, with a small
  line of the whole and two sliders, **Show from** and **Show to**. The chart draws only the points between them. The
  ends cannot cross, the sliders work from the keyboard and read out the point's name, and the choice lasts while the
  board is open (it starts again at the whole range when the points change). Fewer points, or the setting off, show no
  strip. The logic is in `chart-config.ts` (unit tested) and the strip in `LineChartElement`, so both hosts and the area
  chart have it; `timeline.spec.ts` checks it in both hosts.
- **Note:** line and area charts already on boards with eight or more points now show the strip, since the setting has
  always been on for them. Turning it off in the gadget's settings hides it.
- **Process note:** PR 114's branch was rebased and force pushed (with lease) to bring in main before its log entry.
  The repository's rules ask for no force push, even on one's own branch; later branches take main by merging.

### 10. A device's sign in asks and ends on Armature's own pages

- **Checked:** the device flow in a browser, as the `.http` walkthroughs and an MCP client use it.
- **Found:** after signing in, the person saw Spring Security's consent page, which loads a stylesheet from another site,
  unlike Armature's sign in page, which loads nothing from elsewhere. After Allow, the browser ended on `/?success`,
  which the backend answers with a raw `resource-not-found` problem; the developer guide even warned of a "not found"
  page.
- **Changed:** the issuer shows its own consent page (which client asks, the code to compare with the device, what it
  may do, Allow and Cancel) and a page after it ("You are signed in", or "Not signed in" after Cancel or a code that is
  not accepted), in the sign in page's frame. `sign-in.html` is now that frame, with the forms in `sign-in/parts/`.
  The command line client has a name to show. `BrowserSignInTest` covers both ways over real HTTP, and
  `SignedInClients.approveDevice` follows the new consent page.

### 11. The Angular build's size budgets match the app

- **Decided by the owner (2026-12-28):** raise the limits rather than split the bundle.
- **Changed:** in `web/hosts/angular/angular.json`, the initial bundle warns above 2.5 MB and fails above 3 MB (was
  500 kB and 2.5 MB), and a component's stylesheet warns above 6 kB and fails above 10 kB (was 3 kB and 8 kB). Today the
  bundle is 2.29 MB (about 467 kB sent compressed) and the largest stylesheet, the board's, is 4.97 kB, so the build
  is quiet again and a large jump still warns.
- **Checked:** `ng build` prints no budget warning. The two CommonJS notes from the MCP SDK remain; they are not ours.

### 12. A board is shared from its menu

- **Asked for by the owner (2026-12-28):** plan and build a sharing screen. The plan is
  [`.work/specs/SPEC-SHARE-01.md`](../../.work/specs/SPEC-SHARE-01.md).
- **Changed:** a board that offers `arm:share` has **Share board** in its menu, in both hosts. The dialog lists who
  holds a role, shares with a member of the organization as Viewer, Editor, or Owner, and takes a share back with
  **Remove**. People who already hold a role, and the board's owner, are not offered, because the server refuses them.
  A refusal shows its detail in the dialog. In core: `SharingClient`, `sharingView`, `HostBoardRepository.sharingOf`,
  `HostSync.sharing`, and the command in `boardCommands`; the fake board server answers `/user` and `/roleAssignment`.
- **Not done, by decision:** no change of role in place (remove, then share again), and sharing goes straight to the
  server, not through the outbox. Both are in the plan's decisions.
- **Also:** the hosts' copies of the four chart help pages, made from `docs/help` at install, had not been taken
  again after entries 7 to 9. They are now.
- **Checked:** core unit tests for the client, the view, and the command's place in the menu. Both hosts build. The new
  conformance scenarios (`sharing.spec.ts`) and the updated menus in `links.spec.ts` run in CI, as this environment
  has no browser. The guide's **Share a board** page now describes the dialog first.

### 13. Sharing is checked against the real backend

- **Changed:** `sign-in.e2e.spec.ts` gains a scenario that runs in the "Sign in end to end" workflow, in both hosts,
  against the real backend: Alice shares a new board with Bob as a Viewer from **Share board**, Bob signs in and sees
  it, and once Alice removes him the server no longer lists it for him. Entry 12's scenarios use core's fake server,
  so this one checks the dialog against the backend's own `/user` and `/roleAssignment`, its CSRF check, and the
  hosts' proxies.
- **Why not by hand:** this environment has no browser, so the dialog could not be clicked through here.

### 14. The Configuration dialog keeps one size while its tabs change

- **Asked for by the owner (2026-12-28):** some actions change the size of parts of the app with a jumpy transition,
  most of all switching tabs in the configuration dialog.
- **Found:** measured frame by frame in CI at 1400 x 900, the dialog took the height of the open tab, 420 to 527 px in
  React and 416 to 566 px in Angular. Being centered, it moved at the top and the bottom at once, by up to 75 px.
- **Changed (PR 130):** the dialog has one height in both hosts, `min(720px, 100vh - 64px)`. The tab names stay put, a
  long tab scrolls inside, and room is kept for a scroll bar so the width holds too.
- **Checked:** `steady-sizes.spec.ts` records the dialog's box in every frame across all five tabs. It failed in both
  hosts before the fix and passes after.

### 15. Configuring a gadget changes no sizes but the board's width

- **Found:** pressing Configure made the card 36 px taller for its "Configuration Mode" label, and in the panel Save
  sat under the open tab's fields, so it moved by 144 px (React) and 165 px (Angular) between the Bar Chart's two tabs.
- **Changed (PR 131):** the label shows over the top of the card's body, on a solid background (added with the pictures, as the chart showed through the see-through tint); in both hosts the panel's form fills the
  panel with Save pinned to its bottom; "Saved!" shows beside Save instead of under the form.
- **Checked:** `steady-gadget-configuration.spec.ts` records the card's height and Save's box in every frame.
- **Looked at and left alone:** the board's width as a panel opens, a new gadget arriving, and the Board width choice
  all animate smoothly already. The Appearance dialog grows by 18 px on one theme because that theme's type is larger.
- **Pictures:** taken again on `pictures/steady-sizes`, since the guide and README pictures show the dialog.

### 16. A gadget shows it is being configured without covering its body

- **Asked for by the owner (2026-12-30):** the configuration mode label overlaps part of the gadget; find a better way
  to show that a gadget is in configuration mode.
- **Found:** since entry 15 the "Configuration Mode" label floated over the top left of the gadget's body, so it hid
  the top of a chart or a note.
- **Changed:** in both hosts a gadget being configured has a 2 px ring in the theme's brand color around its card, a
  brand tint across its header, and a small "Configuring" tag right after its title. The header keeps its height, so
  the card keeps its size (entry 15 still holds), and while the header's buttons are shown the title ends before them,
  so the tag is never under them. The ring and tint come from the theme's own colors, so the look holds in every
  theme, light and dark, and on a transparent gadget. Opened full size, the gadget shows no ring.
- **Decisions taken:** a ring and header tint rather than a tinted body, so charts keep their colors; the brand color
  rather than the gadget's own color, so it does not look like the edge that lights up when a gadget changes (INC-16d);
  "Configuring" rather than "Configuration Mode", to fit a narrow header.
- **Checked:** `steady-gadget-configuration.spec.ts` now finds the tag and checks that it sits above the body and before
  the header's buttons, and still that the card keeps one height. Both hosts build. Pictures taken again in CI.

### 17. One gadget is configured at a time

- **Asked for by the owner (2026-12-30):** the configuration panel shows one gadget's properties, so choosing
  Configure on another gadget should take any gadget already being configured out of configuration mode.
- **Found:** in both hosts the panel moved to the second gadget, but the first kept its ring, tinted header,
  "Configuring" tag and its **Exit Configuration** button, and it stayed that way until the panel closed for good.
  Each gadget's header only left configuration mode when the panel closed, and switching gadgets does not close it.
- **Changed:** each gadget's header now also listens for the panel opening. When it opens for another gadget, a header
  in configuration mode leaves it, without asking the panel to close or the board to reload. The same rule covers a
  gadget that started in configuration mode because a required setting was empty.
- **Decisions taken:** what was typed for the first gadget is kept, not discarded or asked about. Both hosts already
  save each change as it is typed (after a 100 ms pause), so the only change at risk is one typed in the last moment
  before switching. React already saved it to the first gadget (its timer holds that gadget's save), and in Angular
  the panel now takes that waiting change from the form and saves it to the first gadget before showing the second
  (`DynamicFormComponent.takePendingChange`). Asking "discard your changes?" would fit a form that saves only on
  Save, which this one is not.
- **Checked:** `one-gadget-configured.spec.ts` configures one Bar Chart, types a new title, configures a second, and
  checks in both hosts that only the second shows "Configuring", the panel shows the second's settings, the first
  kept its new title, and closing the panel leaves no gadget in configuration mode. Angular unit tests cover the
  header leaving configuration mode and the form handing over a waiting change.

### 18. A transparent gadget shows the page in a dark theme

- **Reported by the owner (2026-12-30):** the transparent background did not work in React, on gadgets from
  capabilities, in the dark themes, and not only on the Status map.
- **Found:** the setting itself worked: in both hosts, signed in or not, the card lost its fill and shadow for every
  built in and capability gadget type tried, and kept that after saving, reloading and syncing. Two kinds of part
  stayed solid. A Table's heading row is solid so that rows scroll under it, and it was drawn in the card's surface
  color, so every transparent Table (the Servers, Shifts and Support engineers capability gadgets among them) showed a
  band of card across its top; the "Configuring" tag did the same. And the Status map, the capability gadget drawn by an
  MCP App in a frame, stayed light. In a dark theme the frame's color scheme (the host
  page's) is dark while the Status map view's page declared none, so it was light. When the two differ, the browser draws
  the frame's page on an opaque backing of the page's own scheme, so the view sat on a light block on the dark board,
  with or without the card. The host already tells each view its theme (`hostContext.theme`, and
  `ui/notifications/host-context-changed` when it changes), but the Status map view ignored it.
- **Changed:** the host's card now says what the gadget sits on, as `--gadget-surface` (web/hosts/gadget-card.css): the
  card's surface, its tint, or the page's background when the card is transparent, by the gadget's own setting or the
  app wide one. Any part of a gadget that must stay solid uses it, so it matches what is behind the gadget: the Table
  element's heading row and the "Configuring" tag do now, and new elements can do the same. The app wide switch has an
  accessible name in both hosts.
- **Changed:** the Status map view (`backend/src/main/resources/demo/status-map.html`) now takes the host's theme, as the
  MCP Apps SDK's `applyDocumentTheme` does: `data-theme` and `color-scheme` on its root, with a dark set of its map
  colors. The schemes match, nothing is drawn behind the view, and a transparent card shows the page through it. The
  same view serves both hosts, so Angular is fixed with React.
- **Decisions taken:** for app frames the hosts were left alone. A view that ignores the host's theme keeps the browser's light backing
  in a dark theme, which keeps its dark text readable; taking the backing away for it would leave dark text on a dark
  page. The capability guide now tells authors to follow the host's theme.
- **Checked:** `mcp-apps.spec.ts` serves the real Status map view, makes its gadget transparent in Armature dark, and
  checks in both hosts that the card has no fill and that the frame and the view are both dark, then both light after
  switching to Armature light. Before the change the view stayed light and the test failed.
  `transparent-gadget-parts.spec.ts` checks in both hosts, in Armature dark and Cosmic, that a transparent Table's
  heading row is the page's color, with the gadget's own setting and with the app wide one. Number Card tiles, Table
  stripes and the Statistic's icon keep their tints: they are the gadget's content, not its card.
