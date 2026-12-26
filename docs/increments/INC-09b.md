# INC-09b: Armature tells other systems what happened

Spec: [`.work/specs/SPEC-INC-09.md`](../../.work/specs/SPEC-INC-09.md), the INC-09b section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/09b-hub`, from 09a (PR #57).

## 1. Goal and vision link

09a let a service tell Armature what happened. This part is the other direction: another system subscribes at
Armature's own `/hub` and is told, by signed webhook, when a board is published or locked, a pinned answer refreshes,
or a capability's service reports something, instead of polling. The plan's "webhooks are another listener" is now
true, and every event is in one AsyncAPI document. Serves **deliver anywhere**.

## 2. What was built

| Piece | Contents |
| --- | --- |
| `hub` module | `HubSubscription` (callback, event types, secret, last delivery), `HubSubscriptionRepository` with in memory and PostgreSQL adapters (migration `V10__hub_subscription.sql`), `HubService`, `HubController` (`POST /hub` with the secret shown once, `GET /hub`, `GET /hub/{id}`, `DELETE /hub/{id}`) |
| Who receives what | `HubAudience`, a Strategy registry by event class: board events to a subscriber who may read the board, pinned answer events to the person who pinned, capability events to anyone signed in while the capability is registered. Asked as the subscriber at delivery time |
| `HubDeliverer` | After commit, one virtual thread per delivery; CloudEvents 1.0 structured JSON; Standard Webhooks signature with the subscription's secret; three tries (one second, then five); the last outcome kept on the subscription; the callback checked against the allow list each time, redirects off |
| AsyncAPI | `contracts/asyncapi/armature.asyncapi.yaml` (AsyncAPI 3.0): *receive capability event* on `/listener/capability/{capabilityId}` and *send to subscriber* on a subscriber's callback, every message's data by `$ref` to `contracts/events` |
| Docs | `docs/api/hub.md`; the API index and the event catalog point at the hub and the AsyncAPI document |

## 3. Diagrams changed

Module diagrams: the new `hub` module and its dependencies (answer, board, capability, datasource, identity).

## 4. Decisions

Spec decisions 7 and 8 carried out: who receives an event is decided per event type, as the subscriber, when it is
delivered; CloudEvents out in structured mode, with no library. One amendment in the spec: no `.http` walkthrough,
since every `.http` file runs in the build and a delivery needs a callback the file cannot serve.

Worth revisiting first: **any signed in person may subscribe,** to any type, with a callback on the allow list. A
permission for subscribing (`hub:subscribe`) would let an organization limit who can send its events out.

## 5. Evidence

`HubApiTest` on a real port with callbacks served by the test: Alice's subscription to
`dev.armature.board.published` receives a CloudEvent for the board she publishes, whose signature checks out with the
secret from her subscription; Carol, in another organization, subscribed to the same type, receives nothing; a
subscription is not found by anyone else and stops at once when removed; a callback that answers 503 is tried twice
and the subscription shows `lastDelivery` with status 503 and two tries; an internal address and an unknown type are
refused. `HubSubscriptionRepositoryContract` runs against both adapters (PostgreSQL in CI). `AsyncApiContractTest`
checks that every schema has a message, every message's schema exists, and every `@DomainEvent` record is sent.

## 6. Not done and why

- **No permission for subscribing,** as above.
- **Deliveries are not durable.** A delivery in flight when Armature stops is lost; the event publication registry
  keeps the event, not the delivery. Kafka, when adopted, is the durable path.
- **No AsyncAPI validator in CI.** The contract test checks the document's links and coverage, not the AsyncAPI
  specification itself; adding the AsyncAPI CLI is a new dependency for a later increment.
- **Retries are fixed** (two after the first try), with no back off across hours.

## 7. Next part's entry criteria

09c (channels) starts from this merge with every check green.
