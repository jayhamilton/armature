# Four portals or one question: building Armature, and measuring it

*Draft, built from the increment reports in `docs/increments` (INC-00 to INC-10). Not published.*

Every company that sells more than one service ends up with more than one portal. Hosting has its status page,
traffic has its reports, servers have their own manager, and billing has its own. Each one was a sensible decision
by a team that owned its service. Together they hand the customer a job nobody designed: sign in four times, learn
four layouts, and put the answer together yourself.

Armature is my attempt at the other way. It is an open source runtime for boards of gadgets, with an assistant that
builds and changes those boards, where every service arrives as a declared extension instead of another portal. I
built it in eleven increments, each one specified, built in small parts, merged on green CI, and written up. This post
is what those reports add up to, and what happened when I finally measured the claim.

## The idea in one sentence

*The API should tell the client what is possible right now.* That line, from my article on HATEOAS as the cure for
MCP tool bloat, shaped everything. A board carries links for the actions its state allows: lock, publish, configure.
The web hosts draw a button only when the link is there. An agent reads the same links. Withhold `arm:lock` on the
server and the lock control disappears in every host, with no UI change.

## What got built

- **Two hosts, one core (INC-00 to INC-01).** A React host and an Angular host over one framework free package,
  `@armature/core`, local first in IndexedDB and synced once you sign in. One conformance suite runs against both, so
  "the same" is a test, not a promise.
- **Boards with lifecycles (INC-02).** TMF 630 resources with ETags, If-Match, and problem details, and a lifecycle
  that is one JSON definition tested against the Java engine, the browser's state machine, and the link rules.
- **One request builds a board (INC-03).** Ask the assistant for a board and it proposes the whole thing as a diff
  you apply at once and can undo.
- **Live gadgets (INC-04).** Shared custom elements draw the gadgets, fed by data sources and redrawn from one event
  stream.
- **Answers that stay current (INC-05).** Pin an answer and it becomes a gadget bound to its query, not a screenshot.
- **A manifest, not a portal (INC-06 to INC-08).** A service declares its gadgets, data views, commands, events, and
  help in a capability manifest, the way a VS Code extension declares what it contributes. A service that is already an
  MCP server or an A2A agent joins the same way.
- **Deliver anywhere (INC-07 to INC-09).** The same boards reach any MCP client, peer agents over A2A, and channels
  such as email and Teams, with events in and out through a TMF hub.
- **Production shape (INC-10).** An audit trail of every change and every refusal, PostgreSQL row level security per
  organization, a penetration test of REST, MCP, and A2A that found nine issues (six fixed, three recorded for the
  deployment), and a model fallback chain whose fallback rate shows up in health before it quietly becomes the norm.

## The measurement

The plan always ended with a test of the argument: one person, one question, both worlds, counted.

The person is Alice, operations manager at a small company whose online store runs on four services. Her question:
*"Why was my bill higher this month, and is it related to last week's slowdown?"* Answering it needs all four
services. The bill shows USD 84.50 for extra servers, traffic shows the sale's visitors, hosting shows when the site was
slow, and the server list shows what scaling added.

I built four deliberately small portals, each with its own sign in and its own look, and had Playwright walk Alice
through them and through Armature on the same recorded data. A person's time is estimated with the keystroke level
model, since a CI runner's clock says nothing about a person.

| | Four portals | Armature |
| --- | --- | --- |
| Distinct UIs learned | 4 | 1 |
| Screens | 13 | 4 |
| Clicks | 9 | 5 |
| Fields typed | 8 | 3 |
| A person's time, estimated | about 82 s | about 52 s, plus the model's answer |

Two honest caveats. Armature's answer was scripted, because no model runs in CI. A real model adds its own time,
and the break even is about 29 seconds: answer faster and Armature wins on time too; answer slower and the portals win
on time alone. And the portals' 82 seconds leave out the part that is hardest for Alice: putting four facts from four
sites together herself. In Armature the answer arrives put together, with a board she can keep.

## The result that surprised me

I expected the code comparison to be the easy win. It was not, in lines. Each minimal portal is 56 to 79 lines of
TypeScript, HTML, and CSS. Each manifest is 68 to 75 lines of JSON, and the hosting manifest, which declares events, a
command, and settings, is 277.

So *adding a service is a manifest, not a portal* is not a claim about line counts. It is a claim about what the
lines buy. The portal lines buy one more UI that only its visitors see, with code to build, test, and keep. The
manifest lines are data. They put the service in every host, in the assistant's answers, in front of peer agents, and
on every channel, with no new UI and no new code. A real portal is also far larger than these toy ones, so their
counts are a floor.

## What I would tell another team

- **Write the spec before the code, and the report after the merge.** Eleven increments of reports turned into this
  post almost by themselves.
- **Make sameness a test.** One conformance suite across two frameworks caught more drift than any review.
- **Put the rules in the links.** Hosts and agents that follow links needed no change when permissions changed.
- **Measure the claim, and publish the part that did not go your way.** The line counts made the argument more
  precise, not weaker.

## What is still open

The model fallback has only been tested with fakes; it has not yet been tried against a real model. MCP sessions are
not yet bound to the person who opened them, sign in has no lockout of its own, the real messaging channels are not
connected, and the live demo with a real model has not been run end to end. Those are the next steps before a
production release, and the reports list each one.

*Armature is open source at github.com/jayhamilton/armature.*
