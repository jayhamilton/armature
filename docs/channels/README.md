# Channels

How Armature reaches a person outside its own hosts (SPEC-INC-09, 09c and 09d; plan, "Channels: one abstraction for
every way a person is reached"). A **notice** (a subject, a sentence, a few facts, and the link home) is shaped for a
channel by its **renderer** and delivered by its **outbound channel**; the **router** picks channels from the person's
preference and the notice's urgency.

## Capability matrix

| Channel | Id | Interactive | Rich | Image | Plain text only | Length | What a notice becomes | Address |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Email | `email` | no | yes | yes | no | no limit | An HTML page with the facts in a table and the link, plus a plain text part; the subject line is the notice's subject | An email address |
| SMS | `sms` | no | no | no | yes | 160 | One line: the subject and the facts, cut to fit, then the link, never cut | A phone number in international form (`+12015550123`) |
| Microsoft Teams | `teams` | yes | yes | yes | no | about 28 KB | An Adaptive Card 1.5: the subject, the summary, the facts as a fact set, and an *Open* button | An `https` incoming webhook address |
| Slack | `slack` | yes | yes | yes | no | about 40 KB | Block Kit: a header, the summary, the facts as fields (ten at most), and an *Open* button | An `https` incoming webhook address |
| In Armature | `inApp` | no | yes | no | no | no limit | The plain text, in `/notification` | none |

`GET /notificationPreference/me` lists the same capabilities under `availableChannels`. Golden files for every
channel are in `backend/src/test/resources/channel/golden`: the notice a site slowdown sends, and a board digest.

**Every message links home.** Each rendering carries the link to the live board, so a channel is a doorway, never a
copy that goes stale. For now the link is the board resource on Armature's own address
(`armature.channel.link-base`, the issuer unless set): the web hosts have no route that opens one board yet.

## Routing

A person's preference is their channels in the order to try them:

```http
PUT /notificationPreference/me
Content-Type: application/json

{ "channels": [
    { "channel": "teams", "address": "https://example.webhook.office.com/webhookb2/..." },
    { "channel": "sms", "address": "+12015550123", "urgentOnly": true },
    { "channel": "email", "address": "alice@example.com" } ] }
```

The router walks that list, then the in app channel (Chain of Responsibility). A channel marked `urgentOnly` passes a
normal notice on; a channel with no usable address, switched off (`armature.channel.<id>.enabled=false`), or whose
delivery fails passes it on; the first that delivers ends the chain. The in app channel always delivers, so a notice
is never lost. A person with no preference gets in app only. `GET /notification` lists what was sent, newest first
(the last 200, kept in memory), each with every channel tried, why it passed, and exactly what it rendered.

A digest (09d) is different: it goes to each channel it names, at the person's address for that channel, without
falling through.

## What sends notices

| Notice | When | Urgency |
| --- | --- | --- |
| `answer.changed` | A pinned answer's data source pushed a change (a webhook, `cause` `pushed`) and the value is different: to the person who pinned it | normal |
| `digest` | A digest is due, or someone asked to send it now (09d) | normal |

## Delivering to the outbox

No real email, SMS, Teams, or Slack account is connected (SPEC-INC-09, decision 9). Each outside channel does
everything up to the send (it checks the address, its renderer shapes the message to its limits) and then records
the rendering on the notification instead of sending it. Connecting a channel replaces one method,
`OutboxChannel.deliver`, with the provider's call. What each needs:

| Channel | A real connection needs |
| --- | --- |
| Email | An SMTP relay or a mail API account (host, port, credentials or API key, a verified sender address and domain with SPF and DKIM), `spring-boot-starter-mail` or the provider's client, and the relay's host on the allow list |
| SMS | An SMS provider account (Twilio, Vonage, or the carrier's own), a sending number or short code registered for business messaging (10DLC in the US), the API key as a secret, and the provider's host on the allow list. Messages cost money per segment |
| Teams | Per channel, an incoming webhook (Workflows) address, created by a team owner; or, for messages to one person and buttons that call back, a bot registered in Microsoft Entra and the Teams admin center. The webhook host on the allow list |
| Slack | Per channel, an incoming webhook from a Slack app installed in the workspace by an admin; or the app's bot token for messages to one person. `hooks.slack.com` on the allow list |

Secrets go in configuration, never in a preference: a preference holds only the address.

## Adding a channel

A channel is an `OutboundChannel` and a `ChannelRenderer` with the same id, both `@Component`s, the contract test,
and golden files for both demo notices. The `armature-add-channel` skill walks through it. Capabilities contributing
their own channels (`contributes.channels`) waits for a way to run outside code.
