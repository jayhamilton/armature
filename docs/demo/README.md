# The side by side demo

Traditional portals against Armature, measured (SPEC-INC-10, 10e). The script, with the persona and the question, is
[script.md](script.md); the numbers are [measurements.json](measurements.json).

## The result

Measured on Dec 27, 2026 ([measurements.json](measurements.json)), for Alice and her one question:

| | Four portals | Armature |
| --- | --- | --- |
| Distinct UIs learned | 4 | 1 |
| Screens to read or find her way around | 13 | 4 |
| Clicks | 9 | 5 |
| Fields typed | 8 (four sign ins) | 3 (one sign in, one question) |
| Keystrokes | 120 | 107 |
| A person's time, estimated | about 82 s | about 52 s, plus the model's time to answer |

Two things the table does not show. In the portals Alice still has to put the four facts together herself, and that
thinking is not in the 82 seconds; in Armature the answer arrives put together, with a board that keeps it. And the
52 seconds leave out the model: with a real model add its time to answer, which was not measured here (no model runs
in CI). The gap is about 29 seconds, so a model that answers faster than that keeps Armature ahead on time; a slower
one puts the portals ahead on time alone, while Armature still needs fewer UIs, screens, clicks, and fields.

**Code to add a service:**

| Service | Its portal | Its manifest |
| --- | --- | --- |
| Hosting | 62 lines, 3 files (TypeScript, HTML, CSS) | 277 lines of JSON: endpoint, 3 events, data source, gadget, command, menu, 2 settings, help, skill |
| Traffic | 64 lines, 3 files | 68 lines of JSON: endpoint, data source, gadget, help |
| Servers | 56 lines, 3 files | 75 lines of JSON: endpoint, data source, gadget, help |
| Billing | 79 lines, 3 files | 69 lines of JSON: endpoint, data source, gadget, help |

The honest reading: in lines, a manifest is about the size of these portals, and Hosting's, which declares events,
commands, and settings, is larger. The portals here are as small as a portal can be (one table each, no tests, no
sign in behind them), so a real one is far larger. What differs is what the lines buy: a portal is one more UI that
only the people who open it see, while a manifest is data, with no code to build or test, and puts the service in
every Armature host, in the assistant's answers, to A2A peers, and on every channel. The claim *adding a service is a
manifest, not a portal* holds as *no new UI and no new code*, not as *fewer lines*.

## How it is measured

The measurement is a Playwright run (`web/conformance/demo/side-by-side.measure.ts`, workflow *Side by side demo*):

- **Both worlds read the same data:** the mock services' answers at the scenario's *billed* step
  (`web/conformance/fixtures/demo`), served to the portals and to Armature alike, so neither waits on a network.
- **Every step is counted:** clicks, fields typed (and their keystrokes), screens the person has to read or find
  their way around, and the distinct UIs among them.
- **A person's time is estimated** with the keystroke level model (Card, Moran, and Newell): each click is a mental
  preparation (1.35 s), a point (1.1 s), and a press (0.2 s); each field is the same plus moving the hand (0.4 s), and
  0.28 s per keystroke.
- **Sign in is counted on both sides:** each portal's sign in form is typed; the stubbed Armature run signs in with one
  click, so the measurement counts Armature's own sign in form (two fields and a button) as if typed, and lists it
  under `countedNotRun`. Reading the answer is the same work in both worlds and is left out, as is waiting for the system.
- **Armature's answer is scripted:** the assistant's reply and its proposed board come from a recorded answer, not a
  model (decision 10: no tests that need Ollama, no paid model). So the time a real model takes to answer is not in
  the numbers; with the local model, add its answer time to Armature's side.
- **Code to add a service** counts the non blank lines a team writes to put its service in front of a customer: its
  portal's HTML, TypeScript, and CSS, against its capability manifest, and lists what each one gives.

## Running it live

With the real backend and a model, the same script runs by hand:

```bash
cd backend && ./mvnw spring-boot:run                         # :8080, the mock services and Ollama
curl -X POST http://localhost:8080/demo/scenario/billed       # the scenario's billed step
cd web/hosts/react && npm run dev                             # Armature at :4200
cd web/hosts/portals && npm install && npm run dev            # the four portals at :4400
```

Sign in to Armature as `alice@example.com` (password `armature-demo`), ask the question, and apply the board; then do
the same in the four portals. The portals accept any sign in, since they only stand for the traditional journey.

To run the measurement itself: build `@armature/core`, `@armature/elements`, the React host, and the portals, serve the
React host on :4173 and the portals on :4400 (`vite preview`), then in `web/conformance` run
`npx playwright test -c playwright.demo.config.ts` (set `ARMATURE_DEMO_OUTPUT` to keep the numbers).
