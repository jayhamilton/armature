# INC-20a: The assistant reads the capabilities

Spec: [`.work/specs/SPEC-INC-20.md`](../../.work/specs/SPEC-INC-20.md). Branch: `inc/20a-assistant-reads-capabilities`.

## 1. Goal and vision link

**Consolidation without a new monolith** (SPEC-INC-20): asked what is installed, the assistant can now say which
capabilities there are, whether each is working, and what each adds, instead of answering from the guide alone.

## 2. What was built

- **`NavigableResources`,** a port in the agent module for resources the assistant reads beyond boards.
- **`navigate_boards`** lists those families at its start (`alsoReadable`) and reads their hrefs. It still changes nothing.
- **`CapabilityNavigation`:** `/capability` gives every capability with its state, trust, what it adds, and why it failed;
  `/capability/{id}` gives its data views, gadget types, endpoints, agents, commands, help pages, skills (and whether the
  assistant uses them), how many settings it has, its MCP tools with whether each is offered and why not, and the links the
  person is offered, which only an administrator has.
- **The system prompt and the tool's description** say when to read them.
- **The guide stops getting in the way:** a question about what is installed or configured is no longer given the guide's
  sections before the model is asked. Those sections told the model to answer from the guide, which is what happened to the
  owner's question.
- **Five *capabilities* requests** in the tool selection prompt set.
- **Docs:** ADR-0042 (reads through links, not a tool per API), ADR-0029 points to it, the user guide's *The assistant* and
  *Capabilities* pages, and the tool selection page.

## 3. Diagrams changed

None: the capability module already depended on the agent module's ports.

## 4. Decisions

Spec decisions 1 to 6; ADR-0042.

## 5. Evidence

- `AgentToolsTest`: four new tests for the start of navigation, the list, one capability with and without an
  administrator's links, and a capability that is not there.
- `HelpGroundingTest`: *What capabilities are configured?* and *Which tools does the Status map give you?* get no guide
  sections, and the prompt set's non-help requests that do stay within its limit.
- `ToolSelectionScoreTest` checks that the new requests name tools that exist.
- The whole backend suite passed locally on Java 21 (CI builds on Java 25). `ModuleDocumentationTest` could not run here
  for a reason in the local setup, so the capability module's canvas was updated by hand.

## 6. Not done and why

- **Whether a model reads the capabilities when asked** was not measured: the tool selection check needs Ollama, which the
  owner asked not to depend on for now. The five requests are ready for the next run.
- **Listing the Status map's tools** is not covered by `AgentToolsTest`, because its MCP server is reached over a real port;
  `StatusMapCapabilityTest` covers the listing itself.

## 7. Next part's entry criteria

20a merged with every check green. Possible next families: the gadget types and data views with their sources, and the
person's own settings.
