# SPEC-INC-20: The assistant reads the capabilities

Status: **asked for by the owner on 2026-12-30.** He asked the assistant what capabilities were configured; it answered
from the guide and said it had no tool to check. He asked what the tool strategy was and whether every API should be a
tool, read the plan in reply, and said to build it.

## Goal and vision outcome

**Consolidation without a new monolith.** The assistant is where a person asks about everything Armature joins together,
so it has to be able to say what is joined: which capabilities are installed, whether each is working, and what each adds.

## Scope (20a)

- A port in the agent module, `NavigableResources`: a family of hrefs the assistant may read beyond boards.
- `navigate_boards` with no href also lists those families; with one of their hrefs it reads it.
- `CapabilityNavigation` in the capability module: `/capability` (every capability with its state, trust, and what it
  adds) and `/capability/{id}` (its data views, gadget types, endpoints, agents, commands, help pages, skills and whether
  they are used, the number of settings, its MCP tools with whether each is offered and why not, and the links the person
  is offered).
- The tool's description and the system prompt say so.
- Five *capabilities* requests in the tool selection prompt set.
- A question about what is installed or configured is not given the guide's sections before the model is asked, as a
  question about the person's own things is not (SPEC-INC-18, 18c). Those sections told the model to answer from the guide,
  which is how the owner's question was answered from the guide.

## Out of scope

- Any change through these reads: activating, disabling, or changing a capability stays with an administrator.
- Other families (gadget types, data sets, the person's settings), which can follow as more `NavigableResources`.
- Running the tool selection evaluation: it needs a local model (the owner asked not to depend on Ollama runs for now).
- Renaming `navigate_boards`.

## Files and modules touched

`agent` (`NavigableResources`, `AgentTools`, `AgentService`), `capability` (`CapabilityNavigation`); the tool selection
prompts and page; the user guide pages *The assistant* and *Capabilities*; ADR-0042, ADR-0029; the pattern catalog.

## Tests

`AgentToolsTest`: the start of navigation offers the capabilities; the list has each one's state, trust, and what it adds;
one capability names its data view, gadget, skill, and settings; links only for an administrator; an unknown capability
is refused with its help; nobody signed in reads nothing. `ToolSelectionScoreTest` checks the new requests.

## Decisions taken

1. **No new tool.** `navigate_boards` follows more hrefs (ADR-0042), since fewer tools is what the tool selection results
   favor for a small model.
2. **The port lives in the agent module and the capability module implements it,** as for `ContributedToolProvider`, so
   the agent module stays ignorant of capabilities.
3. **Settings are counted, not read,** so no setting's value reaches the model.
4. **A capability's tools are listed only when one capability is read,** since listing asks its MCP servers; a server
   that does not answer is reported in words instead of failing the read.
5. **The name stays `navigate_boards`,** so earlier results stay comparable.
6. **Words that mark a question about this installation** (configured, installed, connected, enabled, disabled, active,
   set up, *do you have*, *give you*, *our*) join *my*, *right now*, and the rest in `HelpQuestion`. A question that asks how
   or why still gets the guide, and the model can still call `search_help`.
