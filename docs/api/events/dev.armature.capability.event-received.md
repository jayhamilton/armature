# `dev.armature.capability.event-received`

A capability's service told Armature that something happened, and Armature took the event in: the webhook was
signed with the secret Armature gave the service's hub, the type is one the capability's manifest declares, and the
event fits the schema declared for it. A repeated delivery of the same service event id is taken in once.

| | |
| --- | --- |
| Record | `CapabilityEventReceived` (`backend/.../capability/CapabilityEventReceived.java`) |
| Raised by | `POST /listener/capability/{id}`, called by the service's hub (SPEC-INC-09, 09a) |
| Schema | [`contracts/events/dev.armature.capability.event-received.v1.schema.json`](../../../contracts/events/dev.armature.capability.event-received.v1.schema.json), version 1 |
| Subject | The capability's id |
| Since | INC-09a |

## Example

```json
{
  "id": "6f1e2d3c-4b5a-4968-8776-5a4b3c2d1e0f",
  "time": "2026-12-26T14:00:01Z",
  "subject": "fiber",
  "eventType": "connection.degraded",
  "eventId": "b3c4d5e6-f7a8-4b9c-8d0e-1f2a3b4c5d6e",
  "eventTime": "2026-12-26T14:00:00Z",
  "affects": ["/demo/fiber"]
}
```

It says what the service reported, not what the service sent: the service's own `event` is checked and dropped.
Anything that needs the service's data reads it through the usual path, as a person.

## Who listens

- **Activation:** a capability that lists `onEvent:<eventType>` (here `onEvent:connection.degraded`) is activated.
- **Data:** alongside it, the listener publishes one `ExternalDataChanged` per address in `affects`, so the gadgets
  and pinned answers over that data are marked stale and refreshed, as for any pushed change.
