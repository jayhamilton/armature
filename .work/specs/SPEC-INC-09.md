# SPEC-INC-09: Events and channels

Status: **decided on 2026-12-26 under [ADR-0025](../../docs/adr/0025-increments-proceed-without-approval.md).**
The decisions below were taken as recommended. Started from `f04264e` (INC-08 complete, PR #56).

The plan's INC-09: "capability `contributes.events` and `onEvent:` activation over in process events; `/hub`
webhooks as a listener; AsyncAPI document for messages and schemas; the Channels abstraction with Email, SMS, Teams,
and Slack adapters, renderers, and the `ChannelRouter`; scheduled digests. Kafka stays deferred."

Expected outcome (plan): "A `connection.degraded` event from the Fiber mock (delivered by webhook) marks a pinned
answer stale, refreshes it, and notifies the customer on their preferred channel; the same digest renders correctly
on all four channels with a link back to the live board; the Kafka readiness checklist is reviewed and still holds."
Documentation: AsyncAPI document; event catalog pages; sequence *event to notification*; channel capability matrix.
Skills: `armature-add-channel`, `armature-add-event`.

## Goal and vision outcome

**Deliver anywhere** (roadmap row 09: "Monday digest of a board posted to Teams and email"). Until now a person saw a
change only when they looked: an open board redrew, a pinned answer refreshed. After INC-09 a service tells Armature
what happened the way real services do (a webhook), Armature tells other systems what happened the same way (its own
`/hub`), and a person is told on the channel they chose, with a link back to the live board, never a copy that goes
stale.

## Split (decision 1)

| Part | Scope | Demo |
| --- | --- | --- |
| **09a** | Events in: `contributes.events` (type, schema, the endpoints it affects, the service's hub); Armature subscribes at the service's TMF `/hub` when the capability is registered, with a signing secret; `POST /listener/capability/{id}` checks the signature (Standard Webhooks), the type, and the schema, then publishes `CapabilityEventReceived` and `ExternalDataChanged` for what it affects; `onEvent:<type>` activation over in process events (a capability's or Armature's own); the Fiber mock gets a `/hub` and sends `connection.degraded`, `connection.restored`, `connection.changed` instead of an in process notice | Real port: pin an answer over *Fiber connection*, move the scenario to `outage`; the Fiber mock's webhook arrives, the pinned answer goes `STALE` then `FRESH` with `Down`; a forged or unsigned call is refused |
| 09b | Events out: Armature's own `/hub` (TMF 630 subscription resource: `POST`, `GET`, `DELETE`), deliveries in CloudEvents structured JSON, signed the same way, after commit, with retries; a subscriber gets only events about what it may read; the AsyncAPI document for both directions with a contract test | API test: a subscriber at a test callback receives `dev.armature.board.published` for a board it can read and nothing for one it cannot; a bad callback host is refused |
| 09c | Channels: the `channel` module with `OutboundChannel`, `ChannelRenderer`, `ChannelCapabilities`, the four adapters and their renderers (email HTML and text, SMS text, Teams Adaptive Card, Slack Block Kit) and the in app channel; `ChannelRouter` (Chain of Responsibility over the person's preferences and the notice's urgency); `/notificationPreference/me`; `/notification` (what was sent, with each rendering); a pinned answer changed by a pushed event notifies its owner | The 09a test goes on: Alice is notified on Teams, her first choice; with Teams turned off, the same notice falls through to email; golden files for every channel |
| 09d | Digests: `/digest` (a board, weekly or daily at a time in a zone, the channels), sent by a ticker or `POST /digest/{id}/send`; built as the owner from each gadget's current value; the same digest rendered on all four channels | API test: Alice's Monday digest of *Customer services* goes to Teams and email; golden files for the digest on all four channels, each with the board link |
| 09e | Docs and report: sequence *event to notification*, channel capability matrix, event catalog pages, C4 views, skills `armature-add-channel` and `armature-add-event`, the Kafka readiness review, the INC-09 summary | (docs only) |

Each part is one branch and pull request (`inc/09a-capability-events` and so on), merged on green checks.

## Scope of INC-09a

1. **Manifest** (engine 1.3.0, a new contribution point): `contributes.events[]`:
   `{ "type", "title", "description"?, "schema"?, "affects"?: [endpoint ids], "hub"?: { "endpoint", "path"? } }`.
   `type` is a dotted lower case name (`connection.degraded`) not declared by another capability; `schema` is a JSON
   Schema for the event's `event` member; `affects` names the capability's own endpoints whose data the event may
   change; `hub` names the endpoint whose TMF hub delivers it (`path` defaults to `/hub`). `onEvent:<type>` joins the
   activation events. The manifest JSON Schema, `ManifestValidator`, the manifest reference, and the contribution
   point catalog change together.
2. **Subscribing** (`CapabilityWebhooks`, capability module): for each hub a registered, enabled capability names,
   `POST {hub}` with `{ "callback": "<base>/listener/capability/<id>", "query": "eventType=a,b", "secret": "<random>" }`
   (`secret` is Armature's extension to the TMF hub, decision 3), and keep the hub's subscription id and the secret
   in memory. At startup, at registration, and every `armature.capability.webhook-retry` (five minutes) for any hub
   that did not answer; `DELETE {hub}/{id}` when the capability is disabled or removed. The callback base is
   `armature.capability.callback-base` (default the issuer); a hub on this backend (`/demo/...`) is told this
   backend's local address, as `EndpointClient` reads it.
3. **Listening** (`CapabilityListenerController`, open path, decision 4): `POST /listener/capability/{id}` with a TMF
   event (`{ "eventId", "eventTime", "eventType", "event": {...} }`) and the headers `webhook-id`,
   `webhook-timestamp`, `webhook-signature` (Standard Webhooks, decision 3). Refused: no subscription or a bad or
   old signature (401 `webhook-signature-invalid`, new problem type with its page), a type the capability does not
   declare or an `event` that fails its schema (400 `invalid-request`). A repeated `eventId` is accepted and
   ignored. Accepted (204): `CapabilityEventReceived` (domain event `dev.armature.capability.event-received`, schema
   and catalog page) and one `ExternalDataChanged` per affected endpoint's address, so `GadgetWatch` and
   `PinnedAnswerRefresher` do what they already do for a pushed change.
4. **`onEvent:<type>`** (`ActivationEvents`): a received capability event, or any Armature domain event whose
   `type()` matches (`onEvent:dev.armature.board.published`), activates every inactive capability that lists it.
5. **Fiber mock:** `/demo/fiber/hub` (`POST`, `GET`, `DELETE`); a scenario move that changes the fiber's data sends
   `connection.degraded` (health went `Down`), `connection.restored` (back to `Good`), or `connection.changed`
   (anything else), signed, to each subscriber whose query matches. `DemoScenario` no longer publishes an in process
   notice for Fiber (decision 5); the other three services keep theirs. `capabilities/fiber/manifest.json` declares
   the three events (version 1.2.0).
6. **Schema validation** of `event` uses `com.networknt:json-schema-validator`, already on the classpath through
   the MCP SDK (decision 6), declared directly.

## Scope of INC-09b

1. **Module `hub`** (allowed dependencies `answer`, `board`, `capability`, `datasource`, `identity`, `patterns`,
   `problem`, `tmf`): `HubSubscription` (`id`, `owner`, `organization`, `callback`, `query` as event types,
   `secret`, `creationDate`, `lastDelivery`), `HubController` (`POST /hub` 201 with the secret shown once,
   `GET /hub` the caller's own, `GET /hub/{id}`, `DELETE /hub/{id}`), JDBC and in memory repositories (migration
   `V10__hub_subscription.sql`).
2. **Who receives what** (`HubAudience`, Strategy registry keyed by event class, decision 7): board events to a
   subscriber who may read the board; pinned answer events to the pinned answer's owner; capability events to
   anyone in an organization while the capability is active. Checked as the subscriber when the event is delivered.
3. **Delivery** (`HubDeliverer`): after commit, on virtual threads; CloudEvents 1.0 structured mode
   (`application/cloudevents+json`, decision 8) with `source` `/armature/<module>`, `subject`, `dataschema`, and the
   event as `data`; signed with the subscription's secret; three tries (1 s, 5 s); the last outcome kept on the
   subscription. Callbacks must pass `EndpointClient.allowed` (local paths or allowed hosts), so a subscription
   cannot point Armature at an internal address.
4. **AsyncAPI:** `contracts/asyncapi/armature.asyncapi.yaml` (AsyncAPI 3.0): the operations *receive capability
   event* (`/listener/capability/{id}`) and *send to subscriber* (a subscriber's callback), every message with its
   payload by `$ref` to `contracts/events/*.schema.json`. `AsyncApiContractTest`: every event schema has a message,
   every message's schema exists, and every `@DomainEvent` record's type is listed.
5. `docs/api/hub.md`. As built: no `.http` walkthrough, since every `.http` file runs in the build and a delivery
   needs a callback that a walkthrough cannot serve; `HubApiTest` serves one instead.

## Scope of INC-09c

1. **Module `channel`** (allowed dependencies `answer`, `board`, `datasource`, `identity`, `patterns`, `problem`,
   `tmf`): `Notice` (`kind`, `urgency` NORMAL or URGENT, `subject`, `summary`, `items` of title and one line value,
   `link` to the live thing), `ChannelCapabilities` (`interactive`, `rich`, `image`, `plainText`, `maxLength`),
   `ChannelRenderer` and `OutboundChannel` (Strategy registries keyed by channel id), `Rendering` (media type,
   body, plain text fallback).
2. **Channels:** `email` (HTML and text, rich), `sms` (one line plus link, 160 characters), `teams` (Adaptive Card
   1.5 in a message, interactive), `slack` (Block Kit, interactive), and `inApp` (always delivers, the last link of
   every chain). The four outside channels **deliver to the outbox** (decision 9): each checks its address (an email
   address, an E.164 number, an `https` webhook address) and records the rendering it would send. No real account is
   connected; the report lists what each needs.
3. **`ChannelRouter`** (Chain of Responsibility): the person's preference entries in order, each
   `{ "channel", "address", "urgentOnly"? }`; an entry that does not take the notice's urgency, a channel that is
   switched off (`armature.channel.<id>.enabled`), or a delivery that fails passes to the next; `inApp` ends every
   chain. Each attempt is kept on the notification.
4. **Resources:** `/notificationPreference/me` (`GET`, `PUT`); `/notification` and `/notification/{id}` (the caller's
   own, newest first, TMF paging) with each attempt and the rendering sent. Notifications are kept in memory, the
   last 200 per person (decision 10); preferences in PostgreSQL (`V11__notification_preference.sql`) or memory.
5. **Trigger:** `PinnedAnswerRefreshed` gains `cause` (`pushed`, `due`, `asked`; additive, schema version 1 gains an
   optional field). A refresh caused by a pushed change that changed the value notifies the owner (`NoticeOnChange`),
   subject the question, one item with the new value, link to the board.
6. **Demo:** Alice's preference is Teams (a demo incoming webhook address on `example.invalid`), then email; Bob has
   none (in app only).
7. **Golden files** for the answer change notice on every channel; a contract test every `OutboundChannel` passes.

## Scope of INC-09d

1. **`Digest`** (channel module): `id`, `owner`, `board`, `schedule` (`{ "every": "week", "day": "MONDAY",
   "time": "08:00", "zone": "America/New_York" }` or `every: day`), `channels` (ids; each sent to the owner's address
   for it from their preference; empty means the router's chain), `nextRun`, `lastRun`. `/digest` (`POST`, `GET`,
   `GET /{id}`, `DELETE /{id}`, `POST /{id}/send`, link `arm:send`); JDBC and in memory (`V12__digest.sql`).
2. **Building** as the owner: the board's title and state, then each gadget's title and its current value as one line
   (`ValueSummary`, Strategy by the value's shape: a statistic, a series, a table, anything else), read through
   `GadgetDataService`; a gadget that cannot be read says so in its line. Link to the board.
3. **Sending:** `DigestTicker` (`armature.digest.tick-ms`, a minute) sends what is due, then sets `nextRun`. Needs
   `board:read`; a digest whose board the owner can no longer read is skipped and says so on `lastRun`.
4. **Golden files** for the Customer services digest on all four channels.

## Scope of INC-09e

Sequence *event to notification*; `docs/channels/README.md` (capability matrix, routing, what a real connection
needs); event catalog pages for the new events; C4 component view with the hub and channels; ADR-0032 (webhooks:
Standard Webhooks signatures, CloudEvents out, TMF events in) and ADR-0033 (channels deliver to an outbox until
connected); skills `armature-add-channel` and `armature-add-event`; `MODEL_INTEGRATION.md` and README notes; the plan's
INC-09 "as built" line; the Kafka readiness review; the INC-09 summary.

## Out of scope

- Real email, SMS, Teams, or Slack accounts and sends (Steve's rule for this increment; decision 9).
- `InboundChannel` (a question asked from Teams, Slack, or a reply): the plan lists it as a port, and no increment
  schedules an adapter yet; no port without an implementation.
- `contributes.channels` (a capability's own channel): it needs a way to run outside code that Armature does not
  have; the channel registry is ready for it.
- UI pages for preferences, notifications, hub subscriptions, and digests: reached through the API and `.http` files
  for now; the hosts show nothing new.
- Kafka, CloudEvents SDK, and binary mode headers (plan: deferred).
- Persistent notifications and a delivery outbox that survives a restart.
- `onCustomerService` activation (still nothing tells Armature which services a customer has).

## Decisions taken

1. **Five parts, events in first.** The plan's headline path (webhook, stale, refresh) is 09a alone, so it is
   reviewed on its own; events out and channels each change security, so each is its own merge.
2. **The service's hub, not a URL in the manifest.** TMF services publish events through `/hub` subscriptions, so
   Armature subscribes like any TMF client; a manifest only says which endpoint's hub. No callback is configured on
   the service by hand.
3. **Standard Webhooks signatures both ways.** An HMAC over `id.timestamp.body` with a per subscription secret,
   timestamps older than five minutes refused: an open specification, simple enough to write in a few lines, and
   what a subscriber of Armature's hub can verify with any library. TMF 630's hub has no secret, so Armature adds
   `secret` to its subscription request; a hub that ignores it gets unsigned calls refused.
4. **The listener is an open path.** A service is not a person and has no Armature token; the signature is its
   proof. Nothing the call carries is trusted beyond "this capability's hub says this happened": it only marks data
   stale, so the refresh reads the service through the usual path, as the person.
5. **Fiber's changes arrive only by webhook.** Keeping the in process notice too would hide whether the webhook path
   works. The other demo services have no hub, so they keep it.
6. **networknt json-schema-validator for event schemas.** It is already in the build (the MCP SDK's validator), is
   maintained and used by many projects, and validates draft 2020-12; declaring it makes the dependency visible in
   the policy table rather than borrowed.
7. **Who receives an event is decided per event type, when it is delivered.** A subscription names event types;
   whether this subscriber may see this event is the same question the REST API answers, asked as them, so a share
   revoked after subscribing stops the deliveries.
8. **CloudEvents out, TMF events in.** Armature's events are already documented as CloudEvents (`docs/api/events`);
   structured JSON mode needs no library. Services speak TMF, so the listener takes TMF events.
9. **Channels deliver to an outbox until connected.** Steve's rule for INC-09 is no real external accounts or sends.
   Each adapter still does everything up to the send (address checks, rendering, limits), so connecting one replaces
   one method; the outbox is what `/notification` shows.
10. **Notifications kept in memory.** They are a record of what was sent, not state anything depends on; persisting
    them waits for real channels, where delivery receipts matter.
11. **The in app channel ends every chain**, so a notice is never lost when every outside channel fails.
