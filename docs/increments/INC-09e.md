# INC-09e: Events and channels in the guides, and the INC-09 summary

Spec: [`.work/specs/SPEC-INC-09.md`](../../.work/specs/SPEC-INC-09.md), the INC-09e section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/09e-docs-report`, from 09d (PR #60).

## 1. Goal and vision link

The last part of INC-09 makes events and channels something another team can follow: the diagrams show where events
come from and go to, the decisions are recorded, and two skills say how to add an event or a channel. Serves
**deliver anywhere** and **a manifest, not a portal**.

## 2. What was built

| Piece | Contents |
| --- | --- |
| Sequence | *Event to notification*: the Fiber hub's signed webhook, the checks, the refresh as Alice, the notice on Teams, and the CloudEvent to hub subscribers |
| Context view | Capability services sending events, hub subscribers, and messaging channels |
| ADRs | ADR-0032 *Webhooks both ways* (TMF hubs in, CloudEvents out, Standard Webhooks signatures); ADR-0033 *Channels deliver to an outbox until a real account is connected* |
| Skills | `armature-add-event` (an Armature event, or a service's); `armature-add-channel` (a channel, and connecting one to a provider); `armature-create-capability` gains *If the service sends events* |
| Plan | The INC-09 entry gets an "as built" line |

The AsyncAPI document (09b), the event catalog pages (09a to 09c), and the channel capability matrix
(`docs/channels/README.md`, 09c) were written with the parts that needed them.

## 3. Diagrams changed

The system context and the new sequence *event to notification*.

## 4. Decisions

ADR-0032 and ADR-0033 record the spec's decisions 2 to 4 and 8 to 11. Nothing new.

## 5. Evidence

Links and diagrams checked by the docs workflow on the pull request.

## 6. The Kafka readiness review

The plan asks that "the Kafka readiness checklist is reviewed and still holds". The checklist is the plan's *Adding
Kafka later* and the event rules in `docs/api/events/README.md`. Reviewed against what INC-09 added:

| Rule | Holds? | Notes |
| --- | --- | --- |
| Events are past tense facts published in process, in the change's transaction | Yes | `CapabilityEventReceived` is published in the listener's request; `PinnedAnswerRefreshed` in the refresh's transaction, as before |
| Stable type, `subject` as the partition key, a schema version, a JSON Schema | Yes | The new event has all four; `AsyncApiContractTest` now checks every `@DomainEvent` has a schema and a message |
| Schemas change only additively | Yes | `dev.armature.answer.refreshed` gained `cause`, an added field, in place, as the rules allow; no field was removed or changed |
| Listeners dedupe on `id` and run after commit | Yes | The hub, the change notices, and activation listen after commit or are harmless twice; the capability listener ignores a repeated service `eventId` |
| Externalizing needs only a dependency and configuration | Yes | The hub is one more listener; Kafka would be another, with the same messages. The AsyncAPI document's send operation is where a Kafka channel binding per topic goes |
| Inbound events become application events through an adapter | Yes, and now shown | The webhook listener is exactly that adapter for HTTP; a `@KafkaListener` adapter would publish the same `CapabilityEventReceived` and `ExternalDataChanged` |
| JSON Schema or Avro decided by the adopting organization's registry | Still open | The plan's open question stands |

Two things to know when Kafka comes: deliveries to hub subscribers are not durable today (a delivery in flight is lost
on restart, the event is kept), and the inbound subscription secrets live in memory. Neither changes the checklist.

## 7. INC-09 summary

Armature now hears from the services it describes and tells people and systems what happened. A capability's service
sends its events by signed webhook from its own TMF hub; Armature checks them and refreshes what they affect. Armature
publishes its own events to subscribers the same way. And a person is told on their channel, in that channel's own
format, with a link back to the live board: when a service changes their pinned answer, and on a schedule for a whole
board.

| Part | PR | What it added |
| --- | --- | --- |
| 09a | #57 | `contributes.events` and `onEvent:`; Armature subscribes at a service's hub with a secret; `/listener/capability/{id}` checks Standard Webhooks signatures, types, and JSON Schemas; the Fiber mock's hub; engine 1.3.0 |
| 09b | #58 | The `hub` module: `/hub` subscriptions, CloudEvents deliveries signed and retried, audiences decided as the subscriber; the AsyncAPI 3.0 document for both directions |
| 09c | #59 | The `channel` module: email, SMS, Teams, Slack, and in app; renderers with golden files; the `ChannelRouter` chain; `/notificationPreference/me` and `/notification`; change notices for pushed refreshes |
| 09d | #60 | Digests: a board weekly or daily, built as the owner from each gadget's value now, sent on named channels or the owner's chain |
| 09e | this | The sequence, the context view, ADR-0032 and ADR-0033, the two skills, the Kafka review |

**The plan's measure:** "A `connection.degraded` event from the Fiber mock (delivered by webhook) marks a pinned answer
stale, refreshes it, and notifies the customer on their preferred channel; the same digest renders correctly on all
four channels with a link back to the live board; the Kafka readiness checklist is reviewed and still holds." It
holds, with one honest qualifier: the channels render and route for real but deliver to the outbox, since no real
account was to be connected in this increment.

- `EventToNotificationTest` on a real port: Alice pins *Is my fiber up?*, the scenario's outage makes the Fiber hub
  send a signed `connection.degraded`, the pinned answer refreshes to `Down`, and Alice gets a notification delivered
  on Teams, her first channel, whose Adaptive Card shows `Down` and opens her board.
- `DigestApiTest` and the golden files: the *Customer services* digest renders on email, SMS, Teams, and Slack, each
  with the board link; sent on Teams and email, each shows the four gadgets' values now.
- The Kafka review is in section 6.

## 8. Not done and why

- **No real sends.** Each channel stops before the provider's call; `docs/channels/README.md` lists what connecting
  each needs (accounts, secrets, an allowed host, and for SMS a registered number and a cost per message). Connecting
  one is the owner's call.
- **No pages in the hosts** for preferences, notifications, hub subscriptions, or digests; all are reached through the
  API for now.
- **Notifications and inbound secrets live in memory;** hub deliveries are not durable.
- **Only pushed changes notify;** a change found by the hourly read tells nobody.
- **Digests are text;** charts are one line, not pictures.
- **One process sends digests;** more than one backend would need a claim on each due digest.
- **Any signed in person may subscribe at `/hub`;** a permission for it would let an organization limit who sends its
  events out.
- **No `InboundChannel`** (questions from Teams or Slack) and no `contributes.channels`: neither has an adapter or a
  way to run outside code yet.
- **Not tried against an outside service or subscriber,** and no model behavior was involved or tested (Steve's rule
  of Dec 21 on Ollama tests holds; INC-09 needed no model).
- **Carried from INC-06:** the Register button still shows to people who may not register.

## 9. Next

INC-10, production shape and the demo, is the last increment in the plan. It was not started here.
