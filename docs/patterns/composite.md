# Composite

Help has one home per page, but more than one source: the repository's own pages, and the pages each
capability brings with it. People, the assistant, and MCP clients should find both the same way, so
consolidation does not mean a second help system for every service.

## Intent

Compose objects so that a client treats one object and a group of objects alike: the whole answers the
same questions as each part.

## The problem in Armature

Before INC-06 the help catalog was one class reading `docs/help` from the classpath. Capabilities
contribute help in their manifests (INC-06b), and those pages must be served at `/help/capabilities/...`,
searched by the assistant's `search_help`, and listed with the rest. Teaching every reader about two
sources would spread the same decision across the help controller, the agent, and the MCP resources.

## Participants

| Role | Class | Responsibility |
| --- | --- | --- |
| Component | [`HelpCatalog`](../../backend/src/main/java/com/addf/backend/armature/help/HelpCatalog.java) | The port every reader depends on: one page, or every page |
| Leaf | [`ClasspathHelpCatalog`](../../backend/src/main/java/com/addf/backend/armature/help/internal/ClasspathHelpCatalog.java) | The repository's pages from `classpath:help/` |
| Leaf source | [`HelpPageProvider`](../../backend/src/main/java/com/addf/backend/armature/help/HelpPageProvider.java) | Contributed pages, read on every lookup; the capability module implements it |
| Composite | [`CompositeHelpCatalog`](../../backend/src/main/java/com/addf/backend/armature/help/internal/CompositeHelpCatalog.java) | Answers as one catalog by asking its parts; the primary `HelpCatalog` bean |

## Class diagram

![Composite class diagram](composite.svg)

Source: [`composite.puml`](composite.puml).

## SOLID callout

**Liskov substitution.** The composite and the classpath catalog are both `HelpCatalog`s and answer the
same way, so nothing that reads help changed when capabilities started contributing pages.

## Tests that prove it

[`CapabilityContributionsApiTest`](../../backend/src/test/java/com/addf/backend/armature/capability/CapabilityContributionsApiTest.java)
reads a capability's page at `/help/capabilities/...` while the capability is registered, and gets `404`
once it is disabled; [`HelpApiTest`](../../backend/src/test/java/com/addf/backend/armature/help/HelpApiTest.java)
still reads the repository's pages through the composite.

## Exercise

Add a third source: pages an organization writes for its own people. Write a `HelpPageProvider` for it and
a test that reads one; notice that `CompositeHelpCatalog` and every reader stay as they are.
