# The side by side demo

Traditional portals against Armature, measured (SPEC-INC-10, 10e). The script, with the persona and the question, is
[script.md](script.md); the numbers are [measurements.json](measurements.json).

## The result

(Filled in from the measured run.)

## How it is measured

The measurement is a Playwright run (`web/conformance/demo/side-by-side.measure.ts`, workflow *Side by side demo*):

- **Both worlds read the same data:** the mock services' answers at the scenario's *billed* step
  (`web/conformance/fixtures/demo`), served to the portals and to Armature alike, so neither waits on a network.
- **Every step is counted:** clicks, fields typed (and their keystrokes), screens the person has to read or find
  their way around, and the distinct UIs among them.
- **A person's time is estimated** with the keystroke level model (Card, Moran, and Newell): each click is a mental
  preparation (1.35 s), a point (1.1 s), and a press (0.2 s); each field adds moving the hand (0.4 s) and 0.28 s per
  keystroke. Reading the answer is the same work in both worlds and is left out, as is waiting for the system.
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
