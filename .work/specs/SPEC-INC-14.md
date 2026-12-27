# SPEC-INC-14: Bring your own data

Status: **asked for by the owner on 2026-12-27,** after an assessment of endpoints as data sources. Step 1 (14a) is
merged, and so is step 2 (14b). The owner asked for step 3 (14c) on 2026-12-27.

## Goal and vision outcome

**Consolidation without a new monolith.** Armature began with the idea behind Jira's dashboards: anyone builds one by
dragging gadgets from a library onto a board. In Jira the data is Jira's. In Armature people bring their own, and Armature
does not own it. The server can already read and reshape an outside API; this increment lets people do it from the screen.

Jira's gadgets do not name an API. They name a **saved filter**, a question someone set up once. Armature's counterpart is
a **dataset**: an endpoint, a path, and a field mapping, saved under a name.

| Who | Does |
| --- | --- |
| An administrator | Connects a service once |
| Someone who knows the data | Makes datasets from it, such as "Open tickets by status" |
| Everyone else | Picks a dataset for a gadget, and sees no JSON |

**The measure for every part:** a real API's data on a board, using only the screen.

## Scope of 14a: endpoints that can be trusted

1. **The Endpoints tab works with a real backend.** Both hosts still called `/api/endpoints` without the session, which
   changes have needed since INC-10c, so nobody could add one from the screen.
2. **Listing endpoints needs a session.** The list offers `arm:create` in its `Link` header to someone who may change
   them; the hosts show the form from that.
3. **Test:** a button that reads the endpoint as the form describes it, before it is saved, and shows the answer and which
   gadgets can draw it as it is.
4. **Every chart, table, and number gadget offers an endpoint,** not only the Bar Chart. A capability's gadget, which comes
   with its data, offers none.
5. **A gadget with a data source never draws sample or typed in values.** It says that it is reading, why it could not, or
   that the answer does not fit. A source that fails later keeps its last values and says that they are old.

Out of scope: choosing fields, saving endpoints in the database, and approving hosts on screen.

## Scope of 14b: datasets

1. **A `Dataset` resource** (TMF 630 conventions): a name, an endpoint, a path, `select`, `map`, and how often to read.
2. **Made by clicking:** the answer is shown as it came; a person picks the list in it and the fields for the name and the
   value. No JSON Pointer is typed.
3. **Count, sum, and group** in the server's shaping, so "tickets by status" needs no change to the service.
4. **Gadgets name a dataset,** and the picker lists datasets that fit the gadget, by the shape of their rows instead of by
   tags. Sources already saved keep working. (Amended while building, decision 10: a gadget may still name a path.)
5. **Datasets are data views,** so the assistant can answer from them and pin the answers.

## Scope of 14c: ready for real use

1. **Endpoints, credentials, and datasets in PostgreSQL,** the credentials encrypted with a key from the environment.
2. **Endpoints belong to an organization,** with row level security, like boards.
3. **Hosts approved on screen** by an administrator, with private and link local addresses always refused.

Until 14c, an endpoint should not hold a credential that matters: endpoints are lost at a restart, and one
organization's gadgets can read through another's.

## Decisions taken

1. **Datasets are made by anyone who may edit boards,** on endpoints an administrator connected. It is what Jira does, and
   the credential stays with the administrator. (The owner was asked on 2026-12-27 and did not object.)
2. **A failed test is a problem,** `data-source-unavailable` or `data-source-invalid`, like a failed read. Both already say
   what happened and have a help page.
3. **A test may use the saved credential** when editing, since the browser never has it. Someone who may test may also
   change the endpoint, so this gives away nothing new.
4. **The test's answer is cut short:** five entries of a list and 200 characters of a text. It is for looking at.
5. **The browser waits for its own change.** A gadget's data names the endpoint it came from, so after a change of
   endpoint a host does not show the old one's data as the new one's.
6. **The elements decide what fits.** `@armature/elements` draws the values, so it also says which gadgets can draw an
   answer; the server does not know the shapes.

### Taken for 14b

7. **A path only adds to the endpoint's address.** It starts with `/` or `?` and has no `..`, however it is written. The
   administrator chose the address, and its credential goes with the request.
8. **A gadget keeps the dataset's id, not a copy.** `DatasetSource` resolves to the source its dataset describes, for the
   gadget's organization, through a new default method `resolve` on `DataSourceStrategy`. So a corrected dataset corrects
   every gadget, and no strategy knows another.
9. **`columns` is a list, not the `map` object,** so a merge patch replaces it whole and its order is kept.
10. **Gadgets may still name a path.** The scope said they may not. Anyone who can change a board can make a dataset for the
    same path, so refusing it would protect nothing and would break the API's users.
11. **A dataset says its shape** (`points`, `series`, `bubbles`, `rows`, `statistic`, the elements' words), because a picker
    cannot read every service to find out. The server refuses a shape that its columns or summary cannot give.
12. **Changing one is for its maker, or for `board:edit` in the organization.** Everyone in the organization may use it.
    Another organization's is not found.
13. **The editor is one element in `@armature/elements`,** not a form in each host, since all of it would be the same.
14. **At most 20 datasets are listed to the assistant,** each on one line, because people write the descriptions and a small
    model has to choose.

### Taken for 14c

15. **An organization's administrator defines its endpoints and approves hosts** (`org:manage`), and so does a Capability
    Admin (`capability:manage`) for the organization they are in. Until now only the latter could, because endpoints were
    everyone's.
16. **An endpoint that came with a capability stays the platform's:** every organization reads it, nobody changes it on
    screen, and it is not in the database, because the manifest already keeps it.
17. **Two lists of hosts.** The operator's, in `armature.datasource.allowed-hosts`, is for everyone and may name a private
    host. An organization's is made on screen, is for its endpoints alone, and holds public hosts only. MCP servers, A2A
    agents, and hub callbacks keep to the operator's.
18. **A host's addresses are checked before every request,** not only when it is approved, since a name can be pointed
    elsewhere later. Link local addresses are refused on both lists.
19. **A saved credential stays with its service.** This narrows decision 3: moving an endpoint to another scheme, host, or
    port, or testing that, needs the credential again. Otherwise one administrator could read a key another had entered.
20. **Without an encryption key Armature starts,** and refuses to save a credential, saying what to set. It never saves one
    as it is. In memory nothing is encrypted, since the key would be beside it.
21. **`DataSourceStrategy.resolve` settles whose a source is,** so `fetch` and the strategies that have no owner stay as
    they were.

## Tests and docs of 14c

`ApprovedHostApiTest`, `EndpointApiTest`, `PublicAddressesTest`, `CredentialCipherTest`, `ConnectionRepositoriesContract` for
both kinds of storage, `RowLevelSecurityTest`, `RestPenetrationTest`, `host-of.test.ts`, and `settings-and-forms.spec.ts` in both
hosts. Docs: ADR-0036, *Define an endpoint*, the security pages, the TMF 630 page, link relations, and the C4 data source
diagram.

## Tests and docs of 14b

`DatasetApiTest`, `DataShapingTest`, `EndpointClientPathTest`, `dataset-form.test.ts`, `host-boards.test.ts`,
`datasets.spec.ts` in both hosts, and `sign-in.e2e.spec.ts` with a real backend. Docs: *Make a dataset*, the data source
topics, the TMF 630 page, link relations, the security page, the C4 data source diagram, and `backend/http/datasets.http`.
