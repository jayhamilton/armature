# INC-09c: A change reaches the person on their channel

Spec: [`.work/specs/SPEC-INC-09.md`](../../.work/specs/SPEC-INC-09.md), the INC-09c section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/09c-channels`, from 09b (PR #58).

## 1. Goal and vision link

09a made a service's change arrive by webhook and refresh the pinned answers over it. This part finishes the plan's
headline path: the person who pinned the answer is told, on the channel they chose, with a link back to the live
board. It adds the Channels abstraction the plan describes (outbound channel, renderer, router) with Email, SMS,
Teams, and Slack. Serves **deliver anywhere**.

## 2. What was built

| Piece | Contents |
| --- | --- |
| `channel` module | `Notice` (subject, summary, facts, link home, urgency), `ChannelCapabilities`, `Rendering`, and the two ports: `ChannelRenderer` (Strategy) and `OutboundChannel` (Adapter) |
| Channels | `email`, `sms`, `teams`, `slack` as `OutboxChannel`s that check the address and stop before the send (decision 9), each switchable off; `inApp`, which always delivers |
| Renderers | Email HTML with a table and a plain text part; SMS one line of 160 characters at most with the link never cut; a Teams Adaptive Card 1.5 with a fact set and an *Open* button; Slack Block Kit with fields and a button; in app text |
| `ChannelRouter` | Chain of Responsibility over the person's channels then in app: urgent only entries pass normal notices, unusable addresses, switched off channels, and failures pass on; each link tried is kept |
| Resources | `GET`, `PUT /notificationPreference/me` (stored in PostgreSQL, migration `V11`, or memory) with every channel's capabilities; `GET /notification`, `/notification/{id}` (the last 200, in memory) with each attempt and its rendering |
| Change notices | `PinnedAnswerRefreshed` gains `cause` (`pushed`, `due`, `asked`; an added field). `NoticeOnChange` tells the owner when a pushed change changed the value, with the question, the new value (`ValueSummary`), and the board link |
| Demo | Alice's preference is Teams (a demo webhook address that is never called), then email |
| Docs | `docs/channels/README.md` (capability matrix, routing, what a real connection of each channel needs); pattern page *Chain of Responsibility*; the refreshed event's page |

## 3. Diagrams changed

Module diagrams: the new `channel` module, and the demo module's new dependency on it.

## 4. Decisions

Spec decisions 9 to 11 carried out: channels deliver to the outbox, notifications are kept in memory, in app ends
every chain. Two details settled while building: an entry's `urgentOnly` defaults to false when absent, and the board
link is the board resource on Armature's address (`armature.channel.link-base`), since the web hosts have no route to
one board yet.

Worth revisiting first: **only pushed changes notify.** A refresh on the hourly tick that finds a new value tells
nobody, on the reasoning that only a service's own event says something happened; a person who pinned an answer over
a source with no webhooks is never told.

## 5. Evidence

`EventToNotificationTest` on a real port: Alice pins *Is my fiber up?*, the scenario moves to its outage, the Fiber
mock's signed webhook arrives, the pinned answer refreshes, and Alice's notifications gain one delivered on Teams
whose Adaptive Card shows `Down` and opens her board. With SMS marked urgent only first, the same notice skips SMS and
is delivered by email as HTML. A preference with an unusable address or an unknown channel is refused at its
pointers. `ChannelRenderingTest` compares every renderer with golden files for the change notice and a board digest;
`OutboundChannelContractTest` holds the four outside channels to one contract; `ChannelRouterTest` covers the chain;
`NotificationPreferenceRepositoryContract` runs on both adapters (PostgreSQL in CI).

## 6. Not done and why

- **No real sends,** by Steve's rule for this increment; `docs/channels/README.md` lists what each channel needs.
- **No page in the hosts** for preferences or notifications; they are reached through the API for now.
- **Only pushed changes notify,** as above.
- **Notifications are lost on restart** (kept in memory).
- **No `InboundChannel`** (asking from Teams or Slack): no adapter is scheduled yet.

## 7. Next part's entry criteria

09d (scheduled digests) starts from this merge with every check green.
