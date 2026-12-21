# INC-03c: MCP authorization

Spec: [`.work/specs/SPEC-INC-03.md`](../../.work/specs/SPEC-INC-03.md), the INC-03c section, with
decisions 18 to 20 taken under [ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch:
`inc/03c-mcp-authorization`, from `main` at `41c42b6` (03b merged, PR #29).

## 1. Goal and vision link

Let any MCP client use Armature's assistant tools as a person, safely: it must sign in, it is told how,
and the tools then do exactly what that person could do. Serves **agents are first class users of the
same resources**: an outside agent gets the same identity, permissions, and help as a person's browser.

## 2. What was built

| Piece | Contents |
| --- | --- |
| Signed in MCP | `/sse` and `/mcp/message` need a bearer token from Armature's issuer (or a session) |
| RFC 9728 | `/.well-known/oauth-protected-resource` from Spring Security 7's own support, naming the issuer; every 401 now says `WWW-Authenticate: Bearer resource_metadata="..."` |
| As the token's person | `McpIdentityConfiguration` replaces Spring AI's SSE transport with one whose context extractor resolves the person on the request's thread; `AgentTools` takes them from the MCP transport context |
| Help over MCP | `HelpResources`: every help page as a resource, `help://<section>/<slug>`, markdown |
| Docs | Security page (what needs sign in, the metadata), spec section and decisions 18 to 20 |

## 3. Diagrams changed

None beyond the module documentation the build regenerates.

## 4. Decisions

Decisions 18 to 20: MCP clients use the existing public client `armature-cli` instead of dynamic
registration; the person travels in the MCP transport context; the whole MCP server needs a token.

## 5. Evidence

- `McpAuthorizationTest` (2), over a real port with the MCP SDK's own client: without a token, `/sse` is
  401 with the metadata pointer, and the metadata names the issuer; with Alice's token, the client sees
  the three tools (and none of the old seven), `navigate_boards` lists her board, and the help resources
  list and read; with Carol's token (another organization), her board is not there.
- `AuthenticationApiTest` updated for the new `WWW-Authenticate` value.
- The full backend suite passes locally.
- GitHub checks: on the pull request.

## 6. Not done and why

- **Dynamic client registration:** decision 18.
- **The host's MCP Apps viewer** does not send a token; nothing in the hosts reaches it since 03b.
- **The panel's diff, Apply, Reject, Undo, and Ask the assistant:** 03d, next.

## 7. Next increment's entry criteria

03d starts from this merge: the hosts send their chat through their own address with the session, as
the board resources already do, so the assistant knows who is signed in.

Size: about 340 changed lines, under the 1,500 guideline.
