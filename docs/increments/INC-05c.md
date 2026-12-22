# INC-05c: The answer card in both hosts

Spec: [`.work/specs/SPEC-INC-05.md`](../../.work/specs/SPEC-INC-05.md), the INC-05c section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/05c-answer-card`, from 05b
(PR #39).

## 1. Goal and vision link

Put *ask, answer, pin, return* in front of people: when the assistant answers with data, the panel shows
the answer as a gadget with a Pin button, and pinning puts it on the board on screen, where it keeps
itself current. Serves **return to information**, and **deliver anywhere** (the same card, the same
element, in both hosts).

## 2. What was built

| Piece | Contents |
| --- | --- |
| Core | `AnswerResource`, `PinnedAnswerResource`, `AnswerClient` (`load`, `pinnedFrom` through `arm:pinnedAnswer`, `pin` through `arm:pin`, `refresh` through `arm:refresh`), `answerConfig` (the element's config from the stored library entry), `canPin`, `canRefresh`; the `answer` part resolver (`answerHref`); `HostSync.answers()` and `HostSync.boardIdOf(number)`, from the repository's new `serverIdOf`; the fake board server can add a gadget on the server, as a pin does |
| React | `AnswerCard`: the question's gadget drawn by its shared element from the answer's data, *Pin to board* while `arm:pin` is offered, pinning to the board on screen; then *Pinned to* the board's title with the pinned answer's state, and a sync so the gadget appears on the board |
| Angular | `AnswerCardComponent`: the same card, the same labels |
| Conformance | *An answer is pinned to the board on screen and its gadget follows a change* (both hosts). `DataStub` moved to `support/` so the data and answer scenarios share it |

## 3. Diagrams changed

None. The sequence *ask, answer, pin, return* comes with 05d, when `present_chart` is the second way in.

## 4. Decisions

None new. The card shows the answer's data as it was answered (or as last refreshed once pinned), and the
pinned gadget on the board reads its own data (decision 9), so the board is live and the chat is a record.

## 5. Evidence

- Core: 133 tests pass (answer client: pin through the link with the board on screen, refusal as a
  problem, no pin without the link; the resolver; the element's config; the repository's server ids);
  the pattern catalog is up to date.
- React: `npm run build` and `npm run lint` (no new warnings). Angular: `ng build`.
- The conformance suite type checks; it runs in both hosts in CI on the pull request (this workspace
  cannot download a browser).
- GitHub checks: on the pull request.

## 6. Not done and why

- **Refresh from the card:** the card offers Pin, not Refresh. Pinned answers refresh themselves, and the
  pinned gadget on the board is live; `arm:refresh` is in core for a client that wants it.
- **A pin icon on pinned gadgets on the board:** the board does not mark which gadgets came from answers;
  the gadget knows nothing of its pinned answer (decision 9). A later increment can add a link from the
  gadget to its pinned answer.

## 7. Next part's entry criteria

05d (`present_chart` dashboard path, sequence, INC-05 summary) starts from this merge with every check
green.
