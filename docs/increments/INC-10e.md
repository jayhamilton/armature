# INC-10e: The side by side demo, measured

Spec: [`.work/specs/SPEC-INC-10.md`](../../.work/specs/SPEC-INC-10.md), the INC-10e section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/10e-side-by-side-demo`, from 10d.

## 1. Goal and vision link

The plan's expected outcome for INC-10: a measured comparison of the traditional model against Armature, with one
persona and one question: time to answer, clicks, distinct UIs learned, and the code needed to add a service. Serves
**the argument** behind every other increment: consolidation without a new monolith, and *adding a service is a
manifest, not a portal*.

## 2. What was built

| Piece | What it does |
| --- | --- |
| Four portals (`web/hosts/portals`) | FiberNet Customer Center, 5G Business Hub, DeviceCare, MyBill: plain TypeScript and Vite, each with its own sign in, navigation, and look, reading the same demo services Armature reads |
| The script ([`docs/demo/script.md`](../demo/script.md)) | Alice, operations manager at Acme Corp, asks *"Why was my bill higher this month, and is it related to last week's fiber outage?"*; the steps in each world |
| The measurement (`web/conformance/demo/side-by-side.measure.ts`) | Playwright runs Alice through the portals and through the React host on the same recorded service answers, counts clicks, fields, keystrokes, screens, and UIs, estimates a person's time with the keystroke level model, and counts the code to add each service |
| Workflow *Side by side demo* (`.github/workflows/demo.yml`) | Builds the hosts and portals, runs the measurement, prints it, and keeps it as an artifact |
| The guide ([`docs/demo/README.md`](../demo/README.md)) | The result, how it is measured, and how to run the demo live |

## 3. Diagrams changed

None here; the demo portals join the container view in 10f.

## 4. Decisions

- **Alice, not a new persona** (amends the spec): she is the demo user, so the live demo needs no new account.
- **A person's time is estimated, not timed:** a CI runner's wall time says nothing about a person, so the keystroke
  level model turns the counted steps into seconds; the wall time is kept as a check.
- **Sign in counts on both sides:** the stubbed Armature run signs in with one click, so its real sign in form is
  counted as if typed, and listed as counted.
- **The answer is scripted** (spec decision 10): no model runs in CI and none is paid for, so a real model's time to
  answer is not in Armature's number; the guide says how large that time can be before the portals are faster.
- **Apply, not pin:** pinning is a click the portals have no match for, so it is left out.

## 5. Evidence

The measured run (Dec 26, 2026, [`docs/demo/measurements.json`](../demo/measurements.json)):

| | Four portals | Armature |
| --- | --- | --- |
| Distinct UIs | 4 | 1 |
| Screens | 13 | 4 |
| Clicks | 9 | 5 |
| Fields (keystrokes) | 8 (120) | 3 (111) |
| A person's time, estimated | about 82 s | about 54 s plus the model's answer |

Code to add a service: each portal is 56 to 79 lines in three languages; each manifest is 68 to 75 lines of JSON,
and Fiber's, with events, a command, and settings, 263. A manifest is not fewer lines than these minimal portals; it
is no new UI and no code, and it reaches every host, the assistant, A2A peers, and the channels.

## 6. Open items

- A real model's time to answer is not measured (no model in CI, and Steve's rule of Dec 21: no Ollama runs asked of
  him). The guide gives the break even: about 28 seconds.
- The portals are deliberately minimal, so their line counts are a floor, not what a real portal costs.
- The live demo (backend, Ollama, both UIs) has not been run end to end in this increment; only the measured, stubbed
  run has.
