# INC-18d: Both apps show the guide's sections

Spec: [`.work/specs/SPEC-INC-18.md`](../../.work/specs/SPEC-INC-18.md). Branch: `inc/18d-hosts-show-sources`.

## 1. Goal and vision link

**Ask instead of hunt** (SPEC-INC-18): the person sees which sections of the guides an answer came from and opens them
beside the board. 18c made the assistant answer from the guides; this part shows it, in the React and Angular apps alike.

## 2. What was built

- **Replies drawn as markdown** in both apps (`AssistantReply`, `app-assistant-reply`): links, bold, and numbered steps
  show. React cleans the HTML with DOMPurify, Angular with its own sanitizer.
- **Links that open where they live** (`assistantReplyLinks` in `@armature/core`, shared): a user guide section opens in
  the help panel at its heading; a developer guide section opens on the guides site in a new tab; a link to a section the
  guides do not have (the card's `invalidLinks`) shows as its words; any other web link opens in a new tab, and anything
  else is words. A help panel link is a fragment (`#help:tasks/share-a-board@steps`), not a data attribute, so Angular's
  sanitizer keeps it.
- **The Sources card** (`help-sources`): *Sources* lists the sections the reply links, or *Help read* the ones it was
  given when it links none; each opens like a link. Core resolves the part (`resolveHelpSources`), the hosts draw it.
- **The help panel opens any page of the guides** from the server (`/help/<section>/<slug>`), not only the gadget and
  Settings pages each app carries, and scrolls to the cited heading (`findHeading`, by the id the guides site gives it).
- **The server's card entries** now carry the help panel's topic and anchor and the section's place on the guides site.
- **Conformance:** `assistant-help.spec.ts`, from a stubbed chat (`fixtures/agui/help-answer.json`) and a stubbed page:
  markdown, the cited link, the link to nowhere shown as words, the Sources card, and the help panel at the section, in
  both apps.

## 3. Diagrams changed

`docs/patterns/index.md` (generated): `resolveHelpSources` as a part resolver.

## 4. Decisions

- A help link in a reply is a URL fragment the host reads on click, since Angular's sanitizer strips data attributes and
  may strip `target`; Angular opens an outside link in a new tab itself for the same reason.
- When the help panel opens, it takes the assistant panel's place, as every side panel does; the conversation is kept
  and comes back when the assistant is opened again.

## 5. Evidence

- `@armature/core`: 228 tests pass, 5 new in `help/help-sources.test.ts`.
- Both apps build. The conformance scenario and the Angular unit tests run in CI (no browser here).
- Backend: `HelpGroundingTest` checks the card's topic, anchor, and site path.

## 6. Not done and why

- The user guide page about this, the developer guide page, the ADR, and the pictures: 18e.

## 7. Next part's entry criteria

18c merged.
