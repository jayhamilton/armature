# Hub: Armature's events by webhook

Another system is told what happened in Armature by webhook instead of polling (SPEC-INC-09, 09b). The `/hub`
resource follows TMF 630's event subscription pattern; deliveries are [CloudEvents 1.0](https://cloudevents.io/) in
structured JSON, signed the [Standard Webhooks](https://www.standardwebhooks.com/) way. The messages and their
schemas are in the [AsyncAPI document](../../contracts/asyncapi/armature.asyncapi.yaml), and each event has a page in
the [event catalog](events/README.md).

## Subscribing

```http
POST /hub
Authorization: Bearer <a person's token>
Content-Type: application/json

{ "callback": "https://subscriber.example.com/armature-events",
  "query": "eventType=dev.armature.board.published,dev.armature.answer.refreshed" }
```

| Member | What it is |
| --- | --- |
| `callback` | Where Armature delivers. Its host must be on `armature.datasource.allowed-hosts` (or it is a path on Armature itself), as for any address Armature reaches, so a subscription cannot point Armature at an internal address. Checked again at every delivery. |
| `query` | `eventType=<type>,<type>`: the types to deliver. Empty or absent means every type. An unknown type is refused (`invalid-request`, pointer `/query`). |

Subscribing needs the `hub:subscribe` permission (Org Admin, Platform Admin; INC-10c), since it sends the
organization's events to another system. The answer is 201 with the subscription and its `secret` (`whsec_...`), which is never shown again. `GET /hub` lists the
caller's own subscriptions, `GET /hub/{id}` reads one with its `lastDelivery` (event, type, time, the callback's last
status, how many tries), and `DELETE /hub/{id}` stops deliveries at once. Anyone else's subscription is not found.

## What is delivered, and to whom

After the change commits, each event goes to every subscription that asked for its type, but only when the
subscriber, asked as themselves at that moment, may see what it is about:

| Events | Delivered to |
| --- | --- |
| `dev.armature.board.*` | A subscriber in the board's organization who may read the board |
| `dev.armature.answer.*` | The person who pinned the answer |
| `dev.armature.capability.event-received` | Anyone signed in, while the capability is registered |

So a share revoked after subscribing stops the deliveries about that board.

```http
POST /armature-events
Content-Type: application/cloudevents+json
webhook-id: 2f9b7c1d-4e3a-4b5c-8d6e-0f1a2b3c4d5e
webhook-timestamp: 1766757600
webhook-signature: v1,K5oZfzN95Z9UVu1EsfQmfVNQhnkZ2pj9o9NDN/H/pI4=

{ "specversion": "1.0", "id": "2f9b7c1d-4e3a-4b5c-8d6e-0f1a2b3c4d5e", "source": "/armature/board",
  "type": "dev.armature.board.published", "subject": "4b8f0a52-71c2-4a9e-8d3f-0c6e5a1b2d34",
  "time": "2026-12-26T14:00:00Z", "datacontenttype": "application/json",
  "dataschema": "https://jayhamilton.github.io/armature/contracts/events/dev.armature.board.published.v1.schema.json",
  "data": { "id": "2f9b7c1d-...", "subject": "4b8f0a52-...", "from": "DRAFT", "to": "PUBLISHED", "...": "..." } }
```

Check the signature: HMAC-SHA256 under the secret (Base64 after `whsec_`) of `webhook-id.webhook-timestamp.body`,
Base64, after `v1,`; refuse a timestamp more than five minutes from now. Any Standard Webhooks library does this. A
callback that does not answer 2xx is tried again after one second and five seconds; the event `id` stays the same, so
dedupe on it.

## Events in: a capability's service

The other direction is the capability's: its manifest declares `contributes.events`, Armature subscribes at the
service's own TMF hub, and the service delivers to `POST /listener/capability/{id}`. See the
[manifest reference](../extension/manifest-reference.md#contributesevents).
