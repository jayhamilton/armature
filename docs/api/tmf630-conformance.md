# TMF 630 conformance

Every Armature resource follows the same TMF 630 rules, so a client that learns them once (the
Armature UI, an MCP client, a peer agent) can read and change any resource. This page lists each
rule, how Armature implements it, the tests that prove it, and the two places Armature deviates on
purpose.

Resources so far (INC-01a, with concurrency control from INC-01b): `/board`, `/board/{id}/row`, `/gadgetInstance`; for sharing
(INC-01c3), `/roleAssignment`, `/user`, and `/role`; the task resource `/boardComposition` (INC-03a); and the
assistant's answers, `/answer` (INC-05a), and the pinned answers made from them, `/pinnedAnswer` (INC-05b). Every request in
[`backend/http/board-resources.http`](../../backend/http/board-resources.http),
[`backend/http/sharing.http`](../../backend/http/sharing.http), and
[`backend/http/board-composition.http`](../../backend/http/board-composition.http) runs one of these rules against a local backend.

## Rules

| Concern | Rule in Armature | Implemented in | Tested by |
| --- | --- | --- | --- |
| Identity | Every resource carries `id`, `href` (relative to the deployment), and `@type`; references to other resources are `{id, href, @type}` | `BoardRepresentations` | `BoardApiTest.createReturns201WithLocationIdHrefTypeAndDraftState`, `RowAndGadgetInstanceApiTest` |
| Polymorphism | `@type` on every resource; gadget instances also carry `@baseType: GadgetInstance`, and their `@type` is the gadget's own (`BarChartGadget`) | `BoardRepresentations` | `RowAndGadgetInstanceApiTest.gadgetInstancesArePlacedAndListedByBoard` |
| Creation | `POST` to the collection returns `201 Created`, a `Location` header equal to the new `href`, and the resource | the controllers | `BoardApiTest`, `RowAndGadgetInstanceApiTest.rowsAreAResourceOfTheirBoard` |
| Attribute selection | `fields=a,b` returns those attributes plus `id`, `href`, `@type`; `fields=none` returns only those three; works on lists and single reads | `QueryEngine` | `BoardApiTest.readReturnsTheBoardAndFieldsSelectsAttributes`, `QueryEngineTest` |
| Filtering | `attr=value`; `attr=a,b` (any of); `attr.gt=`, `.gte=`, `.lt=`, `.lte=`, `.ne=`; dotted paths (`board.id=`) reach nested objects and arrays; several filters must all hold. Values compare as numbers, then ISO 8601 dates, then text | `FilterParser`, `Specification` | `BoardApiTest.filtersMatchByEqualityAnyOfAndOperators`, `QueryEngineTest` |
| Sorting | `sort=title`, `sort=-lastUpdate`, several keys comma separated in priority order; missing values sort last | `QueryEngine` | `BoardApiTest.sortTakesSeveralKeysAndDescendingOrder` |
| Pagination | `offset` (default 0), `limit` (default 20, at most 100); `X-Total-Count` and `X-Result-Count` on every list; `206 Partial Content` when the page holds fewer than the total | `QueryEngine`, `TmfResponses` | `BoardApiTest.aPartialPageIs206WithBothCountHeaders` |
| Unknown attributes | A `fields`, `sort`, or filter attribute the resource does not have is the `invalid-query` problem, listing the known attributes | `QueryEngine` | `BoardApiTest.aBadQueryParameterIsInvalidQuery` |
| Partial update | `PATCH` with `application/merge-patch+json` (RFC 7386) or `application/json-patch+json` (RFC 6902); any other type is `415`. A patch is applied to the representation the client reads; only the resource's editable attributes may change, anything else is `invalid-patch` naming each attribute | `PatchStrategies`, `MergePatch`, `JsonPatch` | `BoardApiTest`, `PatchTest` |
| Deletion | `DELETE` returns `204 No Content`; deleting a row removes its gadget instances | the controllers | `BoardApiTest.deleteRemovesTheBoard`, `RowAndGadgetInstanceApiTest` |
| Entity tags | Every single board, row, and gadget instance response (`GET`, `POST`, `PATCH`) carries `ETag: "<version>"`, a strong tag. Rows and gadget instances carry their board's version, because the board is the unit that saves and conflicts | `IfMatch.etag`, the controllers | `BoardConcurrencyApiTest.readsCarryTheBoardVersionAsAStrongETag` |
| Conditional change | `PATCH` requires `If-Match` (missing: `428 precondition-required`). A tag that does not match the board's current version is `412 board-version-conflict` with `_links.current`, and nothing changes. `If-Match: *` matches any version; a weak tag never matches. `DELETE` and the `POST`s that change a board honor `If-Match` when sent and work without it | `IfMatch`, `ExpectedVersion`, `BoardService` | `BoardConcurrencyApiTest`, `IfMatchTest` |
| Client chosen ids (Armature, not TMF 630) | `POST /board` (and each of its `rows`), `POST /board/{id}/row`, and `POST /gadgetInstance` take an optional `id`, a UUID; anything else is `invalid-request`. A create sent again with an id it already made, on a board the caller may read, answers `200` with the resource as it is, before `If-Match` is checked, so a local first client can retry safely. Deleting a row or a gadget instance answers `204` with the board's new `ETag` | `ClientIds`, `BoardService`, the controllers | `ClientChosenIdApiTest` |
| Lost updates | Every save is a compare and set on the version, in both storage adapters, so two changes racing from the same version cannot both be applied | `BoardRepository.save` and its adapters | `BoardRepositoryContract` (in memory and PostgreSQL) |
| References | A board's `owner` is a reference (`id`, `href`, `@type: User`) to the person who created it, left out for boards older than identity; `organization` is a reference (`id`, `@type: Organization`). Neither can be patched (`422 invalid-patch`) | `BoardRepresentations` | `TenantIsolationApiTest` |
| Sharing resources | `/roleAssignment` lists, creates (`201` with `Location`), reads, and deletes (`204`); assignments never change, so there is no `PATCH`. `/user` and `/role` are read only. All three support `fields`, filters (including dotted paths such as `scope.id=`), `sort`, and paging. A reference names its target's kind with `@type`, or with `@referredType` where it names what an assignment applies to | `IdentityRepresentations`, the three controllers | `SharingApiTest`, `UserAndRoleApiTest` |
| Tenancy (Armature, not TMF 630) | Every board resource needs a signed in user (`401 authentication-required` otherwise), lists only the user's organization's boards, and answers `404` for another organization's board | identity module, `BoardService` | `AuthenticationApiTest`, `TenantIsolationApiTest` |
| Lifecycle transitions (Armature, not TMF 630) | `POST /board/{id}/publish`, `/discard`, `/lock`, `/unlock`, `/archive` move a board between `DRAFT`, `PUBLISHED`, `LOCKED`, and `ARCHIVED`. Each requires `If-Match` and answers `200` with the board and its new `ETag`. An event the state does not allow is `409 transition-not-allowed`; any change to a `LOCKED` or `ARCHIVED` board is `409 board-read-only`. Both problems carry links to what the client can do instead | `BoardService.transition`, `BoardController` | `BoardLifecycleApiTest` |
| Links (Armature, not TMF 630) | Every board and gadget instance carries `_links`: `self`, a `curies` entry for `arm`, and only the actions the actor may take now (`arm:configure`, `arm:remove`, `arm:share`, `arm:publish`, ...). Each relation is documented in the user guide. Responses stay `application/json` | `BoardLinks` ([ADR-0028](../adr/0028-links-assembled-in-house.md)) | `BoardLifecycleApiTest` |
| Task resource (Armature, not TMF 630) | `POST /boardComposition` proposes a whole board (a new one, or a new shape for `board.id`) and answers `201` with the composition, `PROPOSED`, and its diff in `changes`. `POST .../apply`, `/reject`, `/undo` move it through its lifecycle; the state is the precondition, so no `If-Match`. Apply replaces the board's rows and gadgets in one change at `baseVersion`, undo puts them back while the board is still at `appliedVersion`; otherwise `409 composition-out-of-date`. A composition is visible to its author only. Lists, `fields`, filters, and paging as for boards | `BoardCompositionService`, `BoardCompositionController`, `BoardCompositionLinks` | `BoardCompositionApiTest`, `BoardDiffTest`, `BoardCompositionRepositoryContract` |
| Answers (Armature, not TMF 630) | `/answer` lists and reads what the assistant answered with data: the question, the gadget that shows it (`gadget.properties.dataSource` is its data source and query), and the data when it was answered. The assistant's `answer_with_gadget` tool makes them, so there is no `POST`; answers never change, so no `PATCH` or `ETag`. An answer is visible to the person who asked only (`404` for anyone else). Lists, `fields`, filters, and paging as for boards | `AnswerService`, `AnswerController` | `AnswerApiTest`, `AnswerWithDataTest`, `AnswerRepositoryContract` |
| Pinned answers (Armature, not TMF 630) | `POST /answer/{id}/pin` (link `arm:pin`, optional body `{ board: { id } }`) adds the answer's gadget to the board and answers `201` with `Location` and the pinned answer, `FRESH`. A second pin of the same answer is `409 answer-already-pinned`. `/pinnedAnswer` lists and reads your own; `POST /pinnedAnswer/{id}/refresh` (link `arm:refresh`) reads the pinned gadget's data source now and answers `200` with the result, `FRESH` or `FAILED`; while a refresh runs it is `409 transition-not-allowed`. The state is the precondition, so no `If-Match`. Lists, `fields`, filters, and paging as for boards | `PinnedAnswerService`, `PinnedAnswerController`, `PinnedAnswerLinks`, `PinnedAnswerRefresher` | `PinnedAnswerApiTest`, `PinAndReturnTest`, `PinnedAnswerRepositoryContract`, `PinnedAnswerLifecycleTest` |
| Methods | `GET`, `POST`, `PATCH`, `DELETE`; `PUT` is not offered (`405` with `Allow`) | Spring MVC, `ProblemAdvice` | `BoardApiTest.putIsNotOffered` |

Editable attributes: a board's `title`, `description`, `icon`, `contentWidth`; a row's
`structure`; a gadget instance's `title`, `row`, `column`, `order`, `properties`. A board's
`state` changes only through the lifecycle transitions (INC-02a).

## Deliberate deviations

| TMF 630 says | Armature does | Why |
| --- | --- | --- |
| Errors use the TMF error object | RFC 9457 problem details (`application/problem+json`), whose `type` names a help page | [ADR-0019](../adr/0019-rfc9457-problem-details.md) |
| Paths carry the major version (`/tmf-api/{api}/v4/...`) | No version in any path; the API evolves additively and through links and media types | [ADR-0020](../adr/0020-no-version-in-resource-uris.md); `ApiPathTest` enforces it |

## Not yet

- `If-None-Match` and `304 Not Modified` on reads: when the local first UI needs it (INC-01d).
- The `application/hal+json` media type: links are sent in `application/json` until a client asks for more (SPEC-INC-02, decision 6).
- The `/hub` event subscription resource: INC-09.
