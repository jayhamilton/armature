# INC-11f: The READMEs catch up

Spec: [`.work/specs/SPEC-INC-11.md`](../../.work/specs/SPEC-INC-11.md). Branch: `inc/11f-readmes`, on 11e.

## 1. Goal and vision link

11e left the Angular README's screenshots showing the old toolbar, and the owner asked for the READMEs to be updated.
Serves **consolidation**: the first page a reader opens describes what they will find.

## 2. What was built

- **Angular README:** every picture of the screen taken again, and the text on data sources, storage, charts, the
  assistant, and adding a gadget corrected. All of it described the host before INC-01 to INC-07.
- **React README:** was Vite's template; now says what the host is, how to run it, and where things are.
- **Root README:** what works today, both hosts as finished, and building the shared packages first.
- **Backend README:** the assistant's tools, the MCP server's sign in, the model fallback, and Erin among the demo users.
  The hand kept endpoint table now lists only what the OpenAPI description leaves out.
- **`web/packages` README:** the hosts already use both packages.

## 3. Diagrams changed

None.

## 4. Decisions

- **The two pictures of an MCP App in the assistant panel are no longer shown.** The assistant has not sent that card
  since INC-03; apps are gadgets now (INC-07d). The files stay in `documentation/`.

## 5. Evidence

Every relative link in the five READMEs resolves. The documented commands were run from a clean copy. The pictures come
from the running hosts, with example boards and a scripted assistant reply.

## 6. Not done and why

- `backend/AGENTIC_PROTOCOLS.md` still lists steps that were finished in INC-03; it is a working log, not a README.
- The panel's code for showing an MCP App has nothing sending to it, and `/sse` would refuse it without a token.

## 7. Next part's entry criteria

The next increment is the owner's to choose.
