# 33. Channels deliver to an outbox until a real account is connected

## Status

Accepted (SPEC-INC-09, decisions 9, 10, and 11, taken under ADR-0025 on 2026-12-26).

## Context and Problem Statement

The plan's Channels abstraction (outbound channel, renderer, router) arrives in INC-09 with Email, SMS, Teams, and
Slack. Each real channel needs an account with a provider, secrets, and for SMS a registered number and money per
message. The owner's rule for this increment is no real external accounts and no real sends. How is a channel built
and tested so that connecting it later is small and safe?

## Decision Drivers

- Everything that decides what a person receives (routing, rendering, limits, addresses) must be real and tested now.
- Connecting a channel must not change routing or rendering.
- Nothing may be lost when a channel fails, including the channels not connected yet.

## Considered Options

1. Leave channels for the increment that connects the first account.
2. Build each channel against a fake transport port, with a real transport per channel later.
3. Build each channel complete up to the send, record the rendering it would send on the notification (the outbox),
   and replace that one step when an account is connected.

## Decision Outcome

Option 3. `OutboxChannel` checks the address and can be switched off; its renderer has already shaped the message to
the channel's limits; `deliver` records "outbox". `/notification` shows every channel tried and exactly what it
rendered, so the outbox is something people and tests can read. The in app channel always delivers and ends every
chain, so a notice is never lost. Notifications are kept in memory (the last 200 per person): a record of what was
sent that nothing depends on. No transport port is added: with one implementation per channel and none scheduled
beside it, a port would be indirection without variation (plan, "Where not to abstract").

### Consequences

- Good: golden files fix each channel's format; the router's chain is tested without a provider.
- Good: connecting a channel is one method, an allow list entry, and a secret in configuration
  (`docs/channels/README.md` lists what each needs).
- Bad: until then nobody outside Armature is actually reached; the demo shows what would have been sent.
- Bad: notifications are lost on restart; persisting them waits for delivery receipts from real providers.

## More Information

`docs/channels/README.md`, pattern page *Chain of Responsibility*, `ChannelRenderingTest` and its golden files.
