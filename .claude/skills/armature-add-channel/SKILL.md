---
name: armature-add-channel
description: Add a channel through which Armature reaches people (an OutboundChannel, its ChannelRenderer, contract and golden file tests, and the capability matrix), or connect an existing channel to a real provider. Use for a new messaging platform such as WhatsApp or a pager service, or when email, SMS, Teams, or Slack should really send.
---

# Add a channel

A channel is two classes with the same id (plan, "Channels"; SPEC-INC-09, 09c): an `OutboundChannel` that delivers to
an address, and a `ChannelRenderer` that shapes a `Notice` for it. The `ChannelRouter` finds both by id; it does not
change, and neither does anything that sends notices.

## Steps

1. **Pick the id** (lower case, such as `whatsapp`) and write the channel's capabilities: `interactive`, `rich`,
   `image`, `plainText`, `maxLength`. They decide what the renderer may use.
2. **The renderer** (`channel` module, beside `Renderers`): a `@Component` implementing `ChannelRenderer`. Rules:
   - every rendering carries the notice's link home, and the link is never cut;
   - add no facts and drop none unless the channel's length forces it, and then cut the line, not the link;
   - escape what the format needs escaped; give a plain text version in `Rendering.text`;
   - `@DesignPattern(pattern = Pattern.STRATEGY_REGISTRY, role = "ConcreteStrategy", ...)` if it is its own class.
3. **The channel:** extend `OutboxChannel` with the address rule (a predicate and an example for the message), so it
   can be switched off with `armature.channel.<id>.enabled` and delivers to the outbox until connected. Add it to
   `OutboundChannelContractTest` with a usable and an unusable address.
4. **Golden files:** run `./mvnw test -Dtest=ChannelRenderingTest -Dgolden.write=true` after adding the renderer to
   the test's list, read the new files in `src/test/resources/channel/golden`, and commit them.
5. **Docs:** a row in the capability matrix and in *What a real connection needs* in `docs/channels/README.md`, and
   the channel in the preference's allowed list message in `NotificationPreferences`.

## Connecting a channel to a real provider

Only with the owner's agreement: it needs an account, secrets, and sometimes money per message.

1. Replace `deliver` in that channel with the provider's call (an SMTP send, the SMS API, a Teams or Slack incoming
   webhook POST) through an HTTP client with timeouts, redirects off, and the provider's host on the allow list.
2. Secrets in configuration (environment variables), never in a preference or a manifest. A preference holds only
   the address.
3. Throw `DeliveryFailedException` with the provider's reason on any refusal, so the router falls through.
4. Keep the contract test passing with a test double for the provider; add a test tagged so it runs only with the
   provider's sandbox credentials.
5. Update ADR-0033's consequences and `docs/channels/README.md`.
