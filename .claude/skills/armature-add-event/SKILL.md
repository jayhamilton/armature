---
name: armature-add-event
description: Add a domain event to Armature (a past tense fact published in process, with its JSON Schema, catalog page, AsyncAPI message, hub audience, and tests), or declare an event a capability's service sends. Use when something that happened in Armature should be heard by other modules, hub subscribers, or later Kafka, or when a service should tell Armature what happened.
---

# Add an event

Armature's events are facts in the past tense (plan, "Events and pub/sub"): published through Spring's
`ApplicationEventPublisher` in the same transaction as the change, shaped for CloudEvents and Kafka, and since INC-09
delivered to `/hub` subscribers by signed webhook. A service's own events come in the other way, declared in its
capability's manifest. Decide which you are adding.

## A. An event Armature publishes

1. **Name it.** `dev.armature.<module>.<fact>` in the past tense (`dev.armature.board.locked`). A new version of an
   existing event is a new type with a suffix (`.v2`); never change a published one, except to add a field.
2. **The record**, in the module that owns the fact: a `record` with `id` (UUID), `time`, `subject` (the aggregate's
   id, the future partition key), then who and what changed, never the whole resource. Mark it
   `@DomainEvent(namespace = "<module>", name = "<fact>")`, give it `public static final String TYPE` and a `type()`,
   and let it implement the module's event interface if it has one (`BoardLifecycleEvent`, `PinnedAnswerFact`).
3. **Publish it** in the service method that makes the change, inside its transaction, after the save.
4. **The schema:** `contracts/events/<type>.v1.schema.json`, every record component a required property,
   `x-armature-type` and `x-armature-schema-version`. Extend the module's event contract test
   (`AnswerEventContractTest`, `BoardEventContractTest`, `CapabilityEventContractTest`) with the record.
5. **The catalog page:** `docs/api/events/<type>.md` (record, raised by, schema, subject, since, an example, who
   listens) and a row in `docs/api/events/README.md`.
6. **The AsyncAPI message:** a message in `contracts/asyncapi/armature.asyncapi.yaml` under the subscriber channel and
   the `sendToSubscriber` operation, its `data` by `$ref` to the schema. `AsyncApiContractTest` fails until it is there.
7. **Who may hear it:** if the event's family is new, a `HubAudience` (`hub` module) that says who may see it, asked
   as the subscriber, and its `@TransactionalEventListener` in `HubDeliverer`. If the family exists, add the type to
   its audience's `types()`.
8. **Listeners** react with `@TransactionalEventListener(fallbackExecution = true)` (after commit) and dedupe on `id`.
   A listener in another module is an arrow in the module diagram: allow the dependency in `package-info.java`.
9. **Tests and docs:** an API test that does the change and sees the event (a hub subscriber in a real port test is
   the most honest check); regenerate the module diagrams if dependencies changed.

## B. An event a capability's service sends

1. In the manifest, `contributes.events[]`: `type` (dotted lower case, not used by another capability), `title`,
   `description`, a JSON Schema for the TMF event's `event` member, `affects` (the manifest's endpoints whose data it
   changes), and `hub.endpoint` (the endpoint whose TMF hub delivers it). Needs `engines.armature` `^1.3.0`.
2. The service must sign each call the Standard Webhooks way with the `secret` Armature sends in its subscription, and
   send TMF events (`eventId`, `eventTime`, `eventType`, `event`).
3. `onEvent:<type>` in `activationEvents` activates the capability when the event arrives.
4. Nothing in Armature changes: the listener publishes `CapabilityEventReceived` and marks the affected data stale.

## Checks

- `AsyncApiContractTest`, the event contract tests, `ModularityTest`, `HubApiTest`.
- The Kafka readiness rules still hold: stable type, subject as key, additive schemas, idempotent listeners.
