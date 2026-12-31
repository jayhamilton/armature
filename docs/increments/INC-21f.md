# INC-21f: The pictures in the Report theme

Spec: [`.work/specs/SPEC-INC-21.md`](../../.work/specs/SPEC-INC-21.md). Branch: `docs/pictures-in-report`.

## 1. Goal and vision link

**One place to see and act** (SPEC-INC-21): the guide and READMEs show what a new person sees first, now that Report is
the default (21e). The owner asked: "Retake them in Report".

## 2. What was built

- `web/conformance/guide/support.ts`: `picturePage` (was `darkPage`) opens the app in Report, with the device light so
  the backend's sign in form matches.
- The user guide's and both hosts' READMEs' pictures taken again in Report by the Doc pictures workflow. The
  transparent gadget pictures stay in Armature dark, where a gadget has a card to take away, and *Configure a gadget*
  says so. The Angular README's Appearance picture is now `appearance.jpg`, with Report chosen (was `dark-theme.jpg`).
- The landing animation, which records the guides site and not the app, is unchanged.

## 3. Diagrams changed

None.

## 4. Decisions

ADR 0044 updated: the pictures show the first look.

## 5. Evidence

The Doc pictures run on `pictures/report-default` and the pictures committed from it; the Docs and User guide checks
build the guides with them.

## 6. Not done and why

Nothing.

## 7. Next entry criteria

21f merged with every check green.
