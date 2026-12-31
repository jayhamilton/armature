# INC-21d: A picture beside each board's heading

Spec: [`.work/specs/SPEC-INC-21.md`](../../.work/specs/SPEC-INC-21.md). Branch: `inc/21d-board-illustration` (on 21c).

## 1. Goal and vision link

**One place to see and act** (SPEC-INC-21): a board opens with a picture beside its heading, as a report does, which
the owner asked for when he pointed to the use of illustration.

## 2. What was built

- **Backend:** `BoardDetails` has `illustration`: one of the twelve built in illustrations, `none`, or absent. It is
  editable (`BOARD_EDITABLE`), checked (`/illustration` names a wrong one), stored (`V20__board_illustration.sql`), on
  `BoardResource` and `BoardCreate`, kept when a proposal is applied, and in the OpenAPI contract.
- **Core:** `BoardResource`, `BoardDetails`, and `HostBoard` carry it; `HostBoardRepository.updateBoardIllustration`;
  `boardIllustration` says which picture to show: the chosen one, none, or, until someone chooses, one of the four
  pictures both hosts ship (people at work) picked by the board's address on the server, so every host and device shows the same.
- **Both hosts:** the banner shows the picture beside the heading (not on narrow screens). While the board can change,
  a pencil on the picture (**Change the picture**, or **Add a picture** when there is none) opens the built in
  illustrations and **No picture**.
- **Docs:** *Create a board* says how to change a board's picture.

## 3. Diagrams changed

None.

## 4. Decisions

- A board nobody chose a picture for gets one picked for it, rather than none, so boards made before this have one too;
  the pick avoids pictures that say something is wrong (server down, no data, security).
- The picture is a board detail, kept on the server, so everyone who opens the board sees the same one.

## 5. Evidence

- `BoardApiTest`: a board keeps the illustration chosen for it, `none` included; a wrong one is refused at
  `/illustration`.
- `board-illustration.test.ts`: the chosen one or none; a pick that is steady and keyed by the address.
- Conformance `board-picture.spec.ts`: a new board has a picture; it can be changed and taken away.

## 6. Not done and why

- The assistant does not choose pictures for the boards it proposes.

## 7. Next entry criteria

21d merged with every check green.
