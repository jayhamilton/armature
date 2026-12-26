# INC-09a: Services tell Armature what happened

Spec: [`.work/specs/SPEC-INC-09.md`](../../.work/specs/SPEC-INC-09.md), the INC-09a section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/09a-capability-events`, from `f04264e`
(INC-08 complete, PR #56).

## 1. Goal and vision link

Until now Armature learned that a service's data changed only by reading it again, or, for the demo services, from a
notice inside the process. This part makes a service tell Armature the way real services do: a webhook from its TMF
hub, signed, checked against what its manifest declares. The plan's headline path for INC-09 starts here: the Fiber
mock's `connection.degraded` arrives by webhook and the pinned answer over the fiber goes stale and is refreshed.
Serves **deliver anywhere** (changes reach people without them looking) and **a manifest, not a portal** (a service's
events are a few lines of manifest).

## 2. What was built

| Piece | Contents |
| --- | --- |
| `contributes.events` | A new contribution point: `{ "type", "title", "description"?, "schema"?, "affects"?, "hub"? }`, in the schema, the validator (dotted types, unique across capabilities, `affects` and `hub.endpoint` naming the manifest's endpoints, the schema checked against the draft 2020-12 meta-schema) and the model. `onEvent:<type>` joins the activation events. Engine version 1.3.0 |
| `CapabilityWebhooks` | Subscribes at each hub a registered, enabled capability names: `POST {hub}` with the callback, `eventType=` query, and a fresh secret; keeps the hub's id and the secret in memory; unsubscribes on disable or removal; subscribes again at start and every five minutes for a hub that did not answer |
| `POST /listener/capability/{id}` | `CapabilityEvents` checks the Standard Webhooks signature (five minute window), the declared type, and the event's schema; ignores a repeated `eventId`; publishes `CapabilityEventReceived` and one `ExternalDataChanged` per affected endpoint, so `GadgetWatch` and `PinnedAnswerRefresher` do what they do for any pushed change |
| `WebhookSignature` | Standard Webhooks signing and checking in plain JDK code (datasource module), used by the listener, the Fiber mock, and next by Armature's own hub |
| `onEvent:` | `ActivationEvents` activates a capability on a received service event or on one of Armature's own domain events by type |
| Fiber mock | `/demo/fiber/hub` (TMF 630 subscriptions, callbacks only to this backend's `/listener/` paths); scenario moves send `connection.degraded`, `connection.restored`, or `connection.changed`, signed. The scenario no longer tells Armature about Fiber from inside the process. `capabilities/fiber` 1.2.0 declares the three events |
| Contracts and docs | `dev.armature.capability.event-received` schema and catalog page; problem `webhook-signature-invalid` with its help page; manifest reference, contribution point catalog, capabilities README |

## 3. Diagrams changed

Module diagrams: the capability module now depends on the answer module (it listens to pinned answer events for
`onEvent:`). The sequence *event to notification* waits for 09c, when the path reaches a person.

## 4. Decisions

Spec decisions 2 to 6 carried out as written: Armature subscribes at the service's own hub; Standard Webhooks
signatures with a secret Armature adds to the TMF subscription; the listener is an open path whose proof is the
signature; Fiber's changes arrive only by webhook; the networknt validator (already in the build through the MCP SDK)
checks schemas, now declared in the pom, the policy table, and the dependency audit.

Worth revisiting first: **secrets live in memory.** After a restart Armature subscribes again with new secrets and the
old subscriptions at the hub are left behind; a hub that does not expire them keeps calling with a secret Armature no
longer has, and those calls are refused.

## 5. Evidence

`CapabilityWebhooksTest` on a real port: Armature is subscribed at the Fiber hub when it starts, with its listener as
the callback and all three types; a signed declared event is taken once (a repeat is ignored) and marks
`/demo/fiber` changed; an unsigned call, one signed with another secret, one ten minutes old, and one to a capability
with no hub are refused with `webhook-signature-invalid`; an undeclared type and an event that misses its schema are
refused with `invalid-request` at `/eventType` and `/event`; disabling Fiber unsubscribes at the hub and enabling it
subscribes again; and a capability listing `onEvent:connection.degraded` is activated by the event.
`PinAndReturnTest`, unchanged, now passes through the webhook path: the pinned answer over the fiber becomes `Down`
when the scenario moves to its outage. `ManifestValidatorTest` covers the new rules, `ManifestSchemaTest` keeps the
schema and the validator in step, `CapabilityEventContractTest` keeps the event and its schema in step.

## 6. Not done and why

- **Secrets in memory,** as above.
- **Only Fiber has a hub.** The other three demo services still notify from inside the process; giving each a hub
  adds nothing the Fiber path does not show.
- **No retry of a failed subscription faster than five minutes,** and no alert when a hub keeps refusing; the log
  says so.
- **Not tried against a service outside this repository.**

## 7. Next part's entry criteria

09b (Armature's own `/hub` and the AsyncAPI document) starts from this merge with every check green.
