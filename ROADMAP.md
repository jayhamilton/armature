# Roadmap

**Where things stand (December 31, 2026):** every increment planned so far is built and merged, from INC-00 to INC-20.
Nothing is in progress, and no increment is planned yet after INC-20. What is still missing is listed under
[Not built yet](#not-built-yet).

| Built | In progress | Planned next |
| :---: | :---: | :---: |
| ✅ 22 of 22 increments (INC-00 to INC-20, and DOCS-01) | None | None yet |

The full architecture and rationale live in [`docs/plan/armature-plan.md`](docs/plan/armature-plan.md). Each
increment's report in [`docs/increments/`](docs/increments/) says what it built, the evidence, and what it left out and
why. The *Report* column links the last report of each increment, which sums the increment up.

## Increments

The four vision outcomes from the plan: **No assumptions**, **Consolidation** (without a new monolith), **Return to
information**, and **Deliver anywhere**.

### The plan (INC-00 to INC-10)

| Inc | Status | What you can do now | Vision outcome | Pull requests | Report |
| --- | :---: | --- | --- | --- | --- |
| 00a to 00c | ✅ | Build and run one repository with docs, CI, modules, and the pattern catalog | All | 1 to 5 | [INC-00c](docs/increments/INC-00c.md) |
| 00d, 00e | ✅ | Use the same functions, the assistant included, in the React and Angular hosts | Deliver anywhere | 6, 7, 9 | [INC-00e](docs/increments/INC-00e.md) |
| 01 | ✅ | Sign in, share a board, and find it on another device, also after working offline | Deliver anywhere | 10 to 22 | [INC-01d5](docs/increments/INC-01d5.md) |
| 02 | ✅ | Publish, lock, and archive a board; a button shows only when the server offers its link | No assumptions | 23 to 26 | [INC-02c2](docs/increments/INC-02c2.md) |
| 03 | ✅ | Ask the assistant for a board, see the proposal, apply it, and undo it | No assumptions | 27 to 32 | [INC-03e](docs/increments/INC-03e.md) |
| 04 | ✅ | Watch gadgets show live data from the Hosting, Traffic, Servers, and Billing services | Consolidation | 33 to 37 | [INC-04e](docs/increments/INC-04e.md) |
| 05 | ✅ | Pin the assistant's answer; it refreshes itself when the data changes | Return to information | 38 to 41 | [INC-05d](docs/increments/INC-05d.md) |
| 06 | ✅ | Register a service with a manifest: its gadgets, menus, and help appear, and vanish when it is removed | Consolidation | 42 to 46 | [INC-06e](docs/increments/INC-06e.md) |
| 07 | ✅ | Point Armature at an MCP server: its tools reach the assistant and its MCP App becomes a gadget | Consolidation | 47 to 51 | [INC-07e](docs/increments/INC-07e.md) |
| 08 | ✅ | Let a peer agent ask for a board over A2A, acting for a person | Deliver anywhere | 52 to 56 | [INC-08e](docs/increments/INC-08e.md) |
| 09 | ✅ | Have a service's event refresh pinned answers, and get a board's digest every Monday (in an outbox until a channel account is connected) | Deliver anywhere | 57 to 61 | [INC-09e](docs/increments/INC-09e.md) |
| 10 | ✅ | Run the side by side demo, measured, on a backend with an audit trail and row level security | The argument | 62 to 67 | [INC-10f](docs/increments/INC-10f.md) |

### After the plan (DOCS-01, INC-11 to INC-20)

The owner asked for these after trying the plan's result. Each has a spec in `.work/specs/`.

| Inc | Status | What you can do now | Vision outcome | Pull requests | Report |
| --- | :---: | --- | --- | --- | --- |
| DOCS-01 | ✅ | Read one guides site for users and developers, and an OpenAPI description of the REST API | All | 68, 69 | [DOCS-01](docs/increments/DOCS-01.md) |
| 11 | ✅ | Use a toolbar in two bars and a layout panel that keeps up; archive and discard ask first | Deliver anywhere | 70 to 76 | [INC-11g](docs/increments/INC-11g.md) |
| 12 | ✅ | Drag gadgets and see where they land, move them with the keyboard, on one grid of twelve columns | Deliver anywhere | 77 to 80 | [INC-12d](docs/increments/INC-12d.md) |
| 13 | ✅ | Extend Armature with developer skills that a check keeps true; a capability can teach the assistant a skill | Consolidation | 81 to 83 | [INC-13c](docs/increments/INC-13c.md) |
| 14 | ✅ | Connect your own REST services from Settings, as endpoints and datasets you can trust | Consolidation | 84 to 87 | [INC-14c](docs/increments/INC-14c.md) |
| 15 | ✅ | Ask the assistant to read a board and write in its gadgets | No assumptions | 100 | [INC-15a](docs/increments/INC-15a.md) |
| 16 | ✅ | Work in the new look: colors, type, calmer charts, motion, and changes that are seen to arrive | Deliver anywhere | 101 to 104 | [INC-16d](docs/increments/INC-16d.md) |
| 17 | ✅ | Choose one of five themes under Appearance; it follows you to every device | Deliver anywhere | 125 to 129 | [INC-17d](docs/increments/INC-17d.md) |
| 18 | ✅ | Ask the assistant how to use Armature; it answers from the guides and shows their sections | Return to information | 135 to 140 | [INC-18e](docs/increments/INC-18e.md) |
| 19 | ✅ | Try a second demo, a volunteer coordinator's food drive, on the same installation | No assumptions | 146 | [INC-19a](docs/increments/INC-19a.md) |
| 20 | ✅ | Ask the assistant which capabilities are installed, whether each works, and what each adds | Consolidation | 149 | [INC-20a](docs/increments/INC-20a.md) |

### Built between increments

Smaller changes the owner asked for, each in its own pull request.

| What you can do now | Pull requests |
| --- | --- |
| Open the guides on GitHub Pages from **Help**, the landing page, and the sign in page | 88, 89 |
| Read the guides with screenshots, a landing page, and diagrams drawn in one look | 90 to 97 |
| Try the demo as an online store's story | 98 |
| Use chart settings that work (Gradient Fill, Show Data Labels, Show Timeline), and share a board from its menu | 106 to 120, see the [review log](docs/increments/REVIEW-log.md) |
| Keep the Configuration dialog and a gadget's card at one size while you change them | 130 to 132 |
| Open help for each tab of the Settings dialog, inside the dialog | 133, 134 |
| Give one gadget a transparent background, also in dark themes | 141, 150 |
| See the subtitle *A dynamic genai dashboard framework* beside the app's title | 142 |
| Configure one gadget at a time, with a ring that shows which | 147, 148 |
| Show Armature's charts inside Claude Desktop through its MCP server | 152 |

## Not built yet

Each line is recorded in the report or review entry it links, which says why it was left.

**Before a real production release** ([INC-10f](docs/increments/INC-10f.md), sections 7 and 8)

- Run the live demo end to end with a local model, and try fallback by stopping it mid session.
- Choose a second model provider and its keys; there is no OpenAI compatible provider.
- Bind MCP sessions to their person, and put a gateway with sign in throttling in front of the issuer.
- Connect real messaging channels. Email, SMS, Teams, and Slack deliver to an outbox until an account is connected.
- Keep A2A tasks, notifications, and hub deliveries in durable stores, and give the audit trail a retention policy and a
  page in the hosts.
- Have someone other than the builder run a penetration test of a deployed system.

**In the hosts**

- An MCP App starts again when its gadget moves, because browsers reload a moved frame
  ([INC-11g](docs/increments/INC-11g.md)).
- Escape cancels a drag in React only ([INC-12a](docs/increments/INC-12a.md)).
- Rows in the layout panel move with a pointer only ([INC-12b](docs/increments/INC-12b.md)).
- Gadgets that span several rows, and placing gadgets freely ([INC-12c](docs/increments/INC-12c.md)).
- Pages for notifications, preferences, subscriptions, and digests ([INC-10f](docs/increments/INC-10f.md)).
- An organization's default theme, and themes from capabilities ([INC-17d](docs/increments/INC-17d.md)).

**The assistant and outside AI apps**

- The tool selection check has not been run against a model since INC-18, so whether a model uses the new help search,
  data views, and capability reading is not measured ([INC-19a](docs/increments/INC-19a.md),
  [INC-20a](docs/increments/INC-20a.md)).
- Claude on the web and ChatGPT cannot show Armature yet: they need a public https address and a sign in they can renew
  ([Show Armature in Claude or ChatGPT](docs/help/tasks/show-armature-in-claude-or-chatgpt.md)).

**Waiting on a decision by the owner**

- Whether a filter on a dotted path into a plain value is refused ([review log](docs/increments/REVIEW-log.md), entry 2).
- Kafka, and a production identity provider such as Microsoft Entra
  ([plan, open questions](docs/plan/armature-plan.md#open-questions)).

## Demo services and scenario

Four mock services stand in for an online store's portfolio, each built as a separate capability so the demo proves
consolidation rather than asserting it.

| Service | Contributes | Semantic type | Mock REST API | Events |
| --- | --- | --- | --- | --- |
| Hosting | Site health, incidents, support ticket command | `Service`, `Observation` | Sites, incidents, tickets | `site.slowed`, `site.recovered` |
| Traffic | Visitors by day | `Observation` | Sites, days | `traffic.spike` |
| Servers | Server list, automatic scaling | `IndividualProduct` | Servers | `server.added`, `server.removed` |
| Billing | Statement, charges by service, anomaly explanation | `Invoice`, `Order` | Bills, charges | `bill.issued`, `charge.anomaly` |

**The scenario:** a business that runs an online store asks *"Why was my bill higher this month, and is it related
to last week's slowdown?"* The answer needs all four: Hosting shows when the site was slow,
Traffic shows the sale's visitors, Servers shows the two servers scaling added, and Billing shows
what they cost. In the traditional model that is four portals; in
Armature it is one question, one composed board, one pinned answer, and a Teams message when the
credit posts.

Three more capabilities show the other ways in: *Status map* (an MCP server), *Support engineers* (another team's A2A
agent), and *Volunteers* (a food drive coordinator's question, with nothing to do with the store). See
[`capabilities/`](capabilities/README.md).
