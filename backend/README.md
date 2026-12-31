<img src="documentation/logo.png" alt="Armature logo" width="96">

# armature-ms

This is Armature's backend: board resources, sign in and permissions, the assistant, capabilities, and the MCP and A2A servers. The [React](../web/hosts/react/README.md) and [Angular](../web/hosts/angular/README.md) hosts use it.

The service is built with Spring Boot 4.1.0 and targets Java 25.

## Prerequisites

- Java 25 JDK installed and available on your `PATH`
- The project uses the Maven wrapper, so a separate Maven installation is not required
- If you want the backend to serve the Angular frontend assets directly, build the frontend and copy the generated files into `src/main/resources/static/`

## Build and test

From the project root, run:

```bash
./mvnw -q test
./mvnw -q clean package
```

The packaged application will be created in `target/`.

`AgentServiceTest` calls a live local Ollama model, whose answers vary between runs, so it is
tagged `live-model` and left out of the default build. Run it on purpose with Ollama running:

```bash
./mvnw test -Dgroups=live-model -DexcludedGroups=
```

The default build also verifies module boundaries (`ModularityTest`), regenerates the module
diagrams (`ModuleDocumentationTest`), and checks the pattern catalog (`PatternCatalogTest`).

## Run the service

Start the service locally with:

```bash
java -jar target/armature-ms-0.2.4.jar
```

Or, for development mode:

```bash
./mvnw spring-boot:run
```

The API will be available at:

- `http://localhost:8080`

### Board storage

Boards, endpoints, and datasets are kept in memory by default, so the service runs with no setup and a restart starts
empty. To keep them in PostgreSQL (ADR-0003), start the database in `compose.yaml` and run on
the `postgres` profile:

```bash
docker compose up -d
./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres
```

Flyway creates the schema from `src/main/resources/db/migration` on start. The connection settings
are in `application-postgres.properties`; override them with `SPRING_DATASOURCE_URL`,
`SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD`. The tests start their own
PostgreSQL with Testcontainers when Docker is available and skip those tests when it is not.

Changing a board, row, or gadget instance with `PATCH` needs `If-Match` with the `ETag` from your
last read (ADR-0021); `backend/http/board-resources.http` shows each step.

### Signing in

The board resources (`/board`, `/gadgetInstance`) and the sharing resources (`/roleAssignment`,
`/user`, `/role`) need a signed in user (INC-01c, INC-01c3, ADR-0011).
armature-ms is its own OIDC issuer, and five demo users are created at startup, all with the
password `armature-demo`:

| User | Organization | Role (INC-01c2) | Sees |
| --- | --- | --- | --- |
| `alice@example.com` | Default | Org Admin | Every Default board, and may change them |
| `bob@example.com` | Default | none | Only the boards he created and the boards shared with him |
| `dave@example.com` | Default | Support Agent | Every Default board, and may change none (`403`) |
| `carol@globex.example` | Globex | Org Admin | Only Globex boards |
| `erin@example.com` | Default | Capability Admin | Registers and manages capabilities; sees only their own boards and boards shared with them |

Nobody sees another organization's boards (ADR-0022), and a board you may not read answers `404`
(ADR-0024). The full table is `docs/security/permissions.md`.

A board's owner (or an Org Admin) shares it by giving someone a Viewer, Editor, or Owner role on it:
`POST /roleAssignment`, and `DELETE` to take it back (INC-01c3, ADR-0026). Find people with
`GET /user?email=...`. `http/sharing.http` walks through it: Alice shares a board with Bob, Bob
reads it and may not change it, and Alice unshares it.

- **Browser:** open `http://localhost:8080/board`; you are sent to sign in and brought back.
- **Terminal or `.http` file:** use the device flow on the `armature-cli` client (ADR-0023). The
  first two requests in `http/board-resources.http` do it: the first returns a link to open in a
  browser, where you sign in and confirm; the second returns the token every later request sends.

Set `ARMATURE_ISSUER` to the URL clients use when it is not `http://localhost:8080`. For anything
but a demo, set `armature.identity.demo-users.enabled=false` and a real `ARMATURE_BFF_SECRET`.

Endpoints (**Settings, Endpoints** in a web host) may be on any host on the public internet that the organization's
administrator approves on screen. A host inside your network has to be named in `ARMATURE_DATASOURCE_ALLOWED_HOSTS`,
separated by commas; that list is for every organization, and is also the only one for MCP servers, A2A agents,
capabilities' services, and hub callbacks. Addresses that start with `/`, such as the demo services under `/demo`, always
work.

With PostgreSQL, endpoints' keys and passwords are encrypted before they are saved. Give the key in
`ARMATURE_DATASOURCE_CREDENTIAL_KEY`; without it, an endpoint that has a key or password cannot be saved:

```bash
export ARMATURE_DATASOURCE_CREDENTIAL_KEY=$(openssl rand -base64 32)   # keep it: without it, saved credentials are lost
```

### Model provider

The assistant defaults to a local [Ollama](https://ollama.com) model (`qwen3.5:4b`, see `spring.ai.ollama.chat.model` in `application.properties`), so it runs with no API key or account. An Anthropic-backed alternative is available for comparison, toggled via environment variables:

```bash
export AGENT_CHAT_MODEL=anthropic   # defaults to "ollama" if unset
export ANTHROPIC_API_KEY=<your key>
./mvnw spring-boot:run
```

To have one provider answer when another fails, name them in order in `ARMATURE_MODEL_CHAIN`, for example `ollama,anthropic`. Anthropic joins only when it is named and `ANTHROPIC_API_KEY` is set. See [`model-fallback.md`](../docs/agent/model-fallback.md) for how it falls back and how to see that it did.

## API documentation

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI spec (JSON): `http://localhost:8080/openapi` (YAML at `/openapi.yaml`; no version in the path, ADR-0020). The same description is committed as [`contracts/openapi/armature.openapi.yaml`](../contracts/openapi/armature.openapi.yaml); after changing the API, regenerate it with `./mvnw test -Dtest=OpenApiContractTest -Dopenapi.write=true` (ADR-0034)
- Basic service info: `http://localhost:8080/actuator/info`
- Health check: `http://localhost:8080/actuator/health`

## Currently exposed endpoints

The [OpenAPI description](../contracts/openapi/armature.openapi.yaml) lists every REST resource, and a test keeps it equal to the code. These are the addresses beside it:

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/agent/chat` | The dashboard assistant, streamed as AG-UI events over SSE |
| GET, POST | `/sse`, `/mcp/message` | The MCP server; needs a bearer token or a session (see [MCP](#mcp)) |
| POST | `/a2a` | The A2A agent; its card is at `/.well-known/agent-card.json` |
| GET | `/eventStream?board={id}` | A board's changes, as server sent events |
| GET | `/swagger-ui.html`, `/openapi`, `/openapi.yaml` | API documentation |
| GET | `/actuator/health`, `/actuator/info` | Health, and the application's name and version |
| GET | `/.well-known/openid-configuration`, `/oauth2/jwks` | The issuer's discovery document and signing keys |
| POST | `/oauth2/device_authorization`, `/oauth2/token` | Device flow and token endpoint |
| GET | `/oauth2/authorize`, `/login`, `/userinfo`, `/logout` | Browser sign in and sign out |

## Project dependencies

This microservice uses the following core dependencies:

- Spring Boot 4.1.0 and Spring Boot starter modules for web, webflux, REST client, actuator, and testing
- Spring Modulith and jMolecules for the application modules and their checks
- Spring Data JDBC, Flyway, and PostgreSQL for storage (an in memory store runs the demo)
- Spring Security's authorization server, OAuth2 client, and resource server for Armature's own sign in
- Spring AI for the Ollama and Anthropic models and the MCP server, and the A2A Java SDK for Armature's A2A agent and client (INC-08)
- ONNX Runtime and DJL tokenizers for the help search's small embedding model, run inside the backend (INC-18b)
- springdoc-openapi (Swagger UI and the OpenAPI description) and a JSON Schema validator for capability manifests
- Testcontainers for the PostgreSQL tests

The [plan's dependency policy](../docs/plan/armature-plan.md#dependency-policy) gives each one's verdict.

## Agent and model integration

The assistant works through five tools, which the MCP server offers too:

| Tool | What it does |
| --- | --- |
| `navigate_boards` | Reads boards, proposals, and the installed capabilities by following links (INC-20a) |
| `compose_board` | Proposes a new board or changes to one; nothing changes until the person applies it |
| `update_gadget` | Writes into a gadget already on a board: a Text gadget's words, or a gadget's title, subtitle, or labels; the person can undo it |
| `answer_with_gadget` | Answers with live data as a gadget that can be pinned |
| `search_help` | Finds the sections of the user and developer guides that answer a question or explain an error, by keywords and by meaning (INC-18) |

See [`MODEL_INTEGRATION.md`](MODEL_INTEGRATION.md) for the plan these came from, phase by phase.

## MCP

The MCP server is at `http://localhost:8080/sse`. Since INC-03c it needs a bearer token from Armature's issuer, and its tools act as that person; `http/board-resources.http` shows how to get one with the device flow.

GitHub Copilot can connect this way; Codex cannot yet, because it needs streamable HTTP ([Use Copilot and Codex](../docs/developer/extend/copilot-and-codex.md)).

Besides the five tools above, it has two that answer with an [MCP App](https://modelcontextprotocol.io/extensions/apps/overview), an interactive view the client draws in a sandboxed iframe:

- **`present_board_summary`** lists the gadgets on a board. It reads the board last sent with a message to the assistant, kept in memory, so it is empty until someone has used the assistant panel.
- **`present_chart`** draws a bar, area, or pie chart from data the client gives it, and can pin it to the person's board.

Any [client that supports MCP Apps](https://modelcontextprotocol.io/extensions/client-matrix) and can send the token shows them. Claude Desktop does, through a small bridge program; Claude on the web and ChatGPT need a public https address and a sign in they can renew, which Armature does not offer yet ([Show Armature in Claude or ChatGPT](../docs/help/tasks/show-armature-in-claude-or-chatgpt.md)). Armature is also an MCP client: another server's tools and App can become a capability's data and gadgets (INC-07, [`capabilities/README.md`](../capabilities/README.md)).

## Notes

- A web host and the backend are typically run separately during development.
- If you are serving the compiled frontend from the backend, copy the frontend build output into `src/main/resources/static/` before packaging.


