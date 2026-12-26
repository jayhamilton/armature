# 32. Webhooks both ways: TMF hubs in, CloudEvents out, Standard Webhooks signatures

## Status

Accepted (SPEC-INC-09, decisions 2, 3, 4, and 8, taken under ADR-0025 on 2026-12-26).

## Context and Problem Statement

INC-09 makes Armature hear from the services its capabilities describe, and tell other systems what happened in it,
without anyone polling. Both directions travel as HTTP calls between systems that do not share a session or a token
issuer. How does a service know where to call, how does each side know a call is genuine, and what shape does a call
have?

## Decision Drivers

- Services in Armature's world are TMF shaped; their event subscriptions are TMF 630 hubs.
- Armature's own events are already documented as CloudEvents and shaped for Kafka (plan, "Events and pub/sub").
- A forged call must not be able to change anything: it could at most make Armature read a service again.
- No library where a few lines of standard code do, and nothing a subscriber cannot check with common tools.
- An open path that accepts calls must not let a caller make Armature call somewhere else.

## Considered Options

1. **In:** a callback URL configured by hand at each service, with a shared token in a header.
2. **In:** Armature subscribes at the service's TMF hub, with a secret it adds to the subscription, and checks a
   signature on every call.
3. **Out:** TMF events (`eventId`, `eventType`, `event`) to subscribers.
4. **Out:** CloudEvents 1.0 in structured JSON to subscribers.
5. **Signatures:** a bearer token in a header; an HMAC of the body in a header of Armature's own design; the
   Standard Webhooks specification (`webhook-id`, `webhook-timestamp`, `webhook-signature`).

## Decision Outcome

Options 2, 4, and Standard Webhooks.

- **In.** A manifest names the hub (`contributes.events[].hub`). Armature `POST`s TMF 630's `{ callback, query }` and
  adds `secret` (a new random `whsec_` secret per subscription), deletes the subscription when the capability is
  disabled or removed, and subscribes again after a restart. `POST /listener/capability/{id}` is an open path whose
  proof is the signature; the declared type and its JSON Schema are checked; an accepted event only marks data stale,
  so the refresh reads the service again through the usual path, as the person.
- **Out.** `/hub` follows TMF 630; deliveries are CloudEvents in structured mode (`application/cloudevents+json`),
  the event record as `data`, signed with the subscription's secret, after commit, three tries. Who receives an event
  is decided per event type, as the subscriber, at delivery time. Callbacks must be on the allow list, checked again
  at every delivery, and redirects are not followed.
- **Signatures.** Standard Webhooks both ways: HMAC-SHA256 over `id.timestamp.body`, timestamps within five minutes,
  several signatures allowed for rotation, compared in constant time; plain JDK code (`WebhookSignature`).

### Consequences

- Good: a subscriber verifies Armature's calls with any Standard Webhooks library; a service verifies nothing it does
  not already do for its other TMF subscribers, and only adds signing.
- Good: the AsyncAPI document describes both directions with the same messages and schemas Kafka will carry.
- Bad: secrets for inbound subscriptions live in memory; after a restart old subscriptions at a hub are left behind
  until the hub expires them, and their calls are refused.
- Bad: a TMF hub that ignores `secret` cannot deliver to Armature until it signs.

## More Information

`docs/api/hub.md`, `docs/extension/manifest-reference.md` (`contributes.events`),
`contracts/asyncapi/armature.asyncapi.yaml`, sequence *event to notification*.
