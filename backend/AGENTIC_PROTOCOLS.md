# Agentic protocol integration

Tracking the effort to expose this service's dashboard tools over MCP, A2A, and AG-UI.

## Done

- Added `org.springframework.ai:spring-ai-bom:2.0.0` (compatible with this project's Spring Boot 4.1.0).
- Added `spring-ai-starter-mcp-server-webmvc` — MCP server, matches the app's existing servlet/MVC stack. Boots cleanly; autoconfiguration enables tools/resources/prompts/completions capabilities.
- `org.springaicommunity:spring-ai-a2a-server-autoconfigure:0.3.0` was added early on and replaced in INC-08a by the A2A project's own Java SDK, configured in the `a2a` module (SPEC-INC-08, decision 2).
- **A2A (INC-08):** Armature is an A2A agent at `/a2a` with its card at `/.well-known/agent-card.json` and three skills (`compose-board`, `answer-with-gadget`, `summarize-board`), taking a skill's input as a data part or a request in words. Peers act for a person by OAuth token exchange, and both pass the AccessPolicy ([ADR-0031](../docs/adr/0031-a2a-peers-act-for-a-person.md)). Armature also calls other agents: a capability's `A2aSkillSource` reads a peer's skill as a data view. Report: [`INC-08e`](../docs/increments/INC-08e.md).
- Existing hand-rolled `com.addf.backend.armature.agent` package (`AgentController`, `AgentService`, `AgentToolRegistry`) defines two placeholder tools — `list_boards`, `add_gadget` — behind a custom `/api/agent/chat` REST endpoint, not yet connected to Spring AI.

## Next steps

1. **Wire the existing tools into Spring AI's `@Tool` model.** Right now the MCP server logs `No tool methods found in the provided tool objects: []` at boot because `AgentToolRegistry`'s tools aren't `@Tool`-annotated Spring AI beans. Converting `list_boards`/`add_gadget` (or their real implementations) to `@Tool` methods on a registered bean is what will actually make them visible over MCP.
2. ~~**Activate A2A.**~~ Done in INC-08, with the SDK directly rather than the autoconfiguration.
3. **Resolve AG-UI coordinates before adding it.** Two candidates were found, neither confirmed against Maven Central:
   - `com.ag-ui:core` / `client` / `http` (v0.0.1) — official but very early; publish location undocumented.
   - `com.ag-ui.community:spring-ai` / `spring-server` (v1.0.1) — has a Spring AI-backed `LocalAgent`, but appears to be distributed via GitHub Packages rather than Maven Central, which would need extra `<repository>`/auth config in `pom.xml`.
   Check both repos' current READMEs directly before picking one — this space was moving fast as of research time (Aug 2026).
4. **Set MCP server config** in `application.properties` (currently empty) — e.g. `spring.ai.mcp.server.name`, transport/endpoint settings — once there's something real to expose.
5. **Decide the relationship between `/api/agent/chat` and the MCP/A2A-exposed tools** — keep it as a simple custom chat API alongside the protocol-standard interfaces, or fold it into one of them.
