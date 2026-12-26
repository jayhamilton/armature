# INC-09d: A board on a schedule

Spec: [`.work/specs/SPEC-INC-09.md`](../../.work/specs/SPEC-INC-09.md), the INC-09d section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/09d-digests`, from 09c (PR #59).

## 1. Goal and vision link

The roadmap's row for INC-09 is "Monday digest of a board posted to Teams and email". 09c gave Armature channels; this
part sends a whole board through them on a schedule: every gadget's value now, one line each, with the link back to
the live board. Serves **deliver anywhere**: the board reaches people who never open Armature.

## 2. What was built

| Piece | Contents |
| --- | --- |
| `Digest` | A board, a schedule (`every` week on a day, or day, at a time in a zone; `next` keeps the local time across a change of clocks), the channels to send on (each at the owner's address for it, or the owner's chain when none), the next run and the last |
| Storage | `DigestRepository` with in memory and PostgreSQL adapters (migration `V12__digest.sql`) |
| `DigestBuilder` | As the owner: the board's title and state, then each gadget in the board's order with `ValueSummary` of its value read through its own data source; a gadget that cannot be read says so in its line |
| `DigestService` and `DigestTicker` | Make, read, remove (only one's own, of a board one may read); send now; every minute, send what is due as its owner and move the schedule on; a board the owner can no longer read is skipped, and `lastRun` says why |
| `/digest` | `POST`, `GET`, `GET /{id}`, `DELETE /{id}`, `POST /{id}/send` (`arm:send`, with its relation page); `lastRun` links the notification that shows what each channel was sent |

## 3. Diagrams changed

Module diagrams: the channel module now uses the datasource module (gadget values).

## 4. Decisions

None new beyond the spec. Settled while building: a digest sent on named channels goes to each of them without
falling through (a digest is asked for on those channels), while a digest with no channels uses the owner's chain; and
the schedule defaults are a weekly digest at 08:00 UTC when `every`, `time`, or `zone` is left out.

Worth revisiting first: **the digest is text.** Each gadget is one line; a chart is "latest 21.7 (Dec 8), 9 points",
not a picture. Channels that can carry images (email, Teams, Slack) would show more with a rendered chart, which needs
server side rendering of gadgets.

## 5. Evidence

`DigestApiTest` on a real port during the demo's outage: Alice's Monday digest of *Customer services* on Teams and
email is due on a Monday at 08:00 in New York; sent now, its Teams card has the four gadgets as facts, the fiber
showing `Down`, and an *Open* button to the board, and its email is HTML with the same values and link, to her address.
The same digest, built as Alice, renders on email, SMS, Teams, and Slack, each with the board link. A digest made due
is sent by the ticker's call and its next run moves on. Carol can neither read Alice's digest nor make one of her
board, and an unknown schedule, time, zone, or channel is refused at its pointers. `DigestScheduleTest` covers weekly
and daily runs across the March change of clocks; `DigestRepositoryContract` runs on both adapters (PostgreSQL in CI);
the golden files from 09c hold the digest's rendering on every channel.

## 6. Not done and why

- **Text only,** as above.
- **One ticker per process.** Two backends would both send a due digest; a lock or a claim on the row is needed before
  Armature runs on more than one node.
- **No page in the hosts** for digests; reached through the API.

## 7. Next part's entry criteria

09e (the INC-09 docs and summary) starts from this merge with every check green.
