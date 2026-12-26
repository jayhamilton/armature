# Chain of Responsibility

A notice must reach a person even when the channel they prefer is down, and the order of channels is theirs to set,
not Armature's. This pattern lets each channel try, and pass the notice on when it cannot take it.

## Intent

Pass a request along a chain of handlers; each either handles it, which ends the chain, or passes it to the next.
The sender does not know which handler will take it.

## The problem in Armature

Before INC-09 a change reached a person only if they were looking. Channels (email, SMS, Teams, Slack) fail in
ordinary ways: an address missing, a channel switched off, a provider down. A notice that fails on Teams should go
by email, and one that fails everywhere should still be kept, never lost.

## Participants

| Role | In Armature | Responsibility |
| --- | --- | --- |
| Client | [`ChannelRouter`](../../backend/src/main/java/com/addf/backend/armature/channel/ChannelRouter.java) | Builds the chain from the person's preference, then the in app channel, and walks it |
| Handler | [`OutboundChannel`](../../backend/src/main/java/com/addf/backend/armature/channel/OutboundChannel.java) | Delivers, or fails with `DeliveryFailedException`, which passes the notice on |
| Concrete handlers | `Channels.Email`, `Sms`, `Teams`, `Slack`, `InApp` | One messaging platform each; the in app channel always takes the notice, so it ends every chain |

A link is also passed over without trying when the person marked it for urgent notices only and the notice is not
urgent. Every link tried is kept on the notification (`/notification/{id}`), with why it passed.

## The same pattern for model providers (INC-10d)

[`FallbackChatModel`](../../backend/src/main/java/com/addf/backend/armature/model/FallbackChatModel.java) is the client
of a second chain: each [`ModelProvider`](../../backend/src/main/java/com/addf/backend/armature/model/ModelProvider.java)
answers the assistant's turn, or fails and passes it to the next, in the order `armature.model.chain` sets. See
[`docs/agent/model-fallback.md`](../agent/model-fallback.md).

## How to extend

A new channel joins a chain by being named in a person's preference; the router does not change. See the
`armature-add-channel` skill.

## See also

[Strategy with registry](strategy-registry.md), which finds each channel and renderer by id;
[`docs/channels/README.md`](../channels/README.md).
