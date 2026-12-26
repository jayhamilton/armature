# API

The same board and gadget resources serve the Armature UI, MCP clients, peer agents, and channels, so the API reference is the contract that lets Armature deliver anywhere.

- [TMF 630 conformance](tmf630-conformance.md): the query, patch, and identity rules every resource follows, and the two deliberate deviations (RFC 9457 errors, no version in paths).
- Errors: every error is an RFC 9457 problem whose help page is in [`docs/help/problems/`](../help/problems/) ([ADR-0019](../adr/0019-rfc9457-problem-details.md)).
- [Event stream](event-stream.md): a board's events over Server Sent Events, with replay after a reconnect (INC-04c).
- [Hub](hub.md): subscriptions to Armature's events, delivered by signed webhook as CloudEvents, and how capabilities' services send events in (INC-09).
- [Domain events](events/README.md) and the [AsyncAPI document](../../contracts/asyncapi/armature.asyncapi.yaml) for both directions (INC-09b).
- Try it: [`backend/http/board-resources.http`](../../backend/http/board-resources.http).
- The OpenAPI description: [`contracts/openapi/armature.openapi.yaml`](../../contracts/openapi/armature.openapi.yaml), generated from the code and kept equal to it by `OpenApiContractTest` ([ADR-0034](../adr/0034-openapi-description-generated-and-committed.md)). A running backend serves the same at `/openapi` (JSON) and `/openapi.yaml`, browsable at `/swagger-ui.html`.

Link relations are in [`link-relations.md`](link-relations.md).
