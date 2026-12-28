# INC-17c: The theme follows the person

Spec: [`.work/specs/SPEC-INC-17.md`](../../.work/specs/SPEC-INC-17.md). Branch: `inc/17c-appearance-saved`.

## 1. Goal and vision link

**Deliver anywhere:** a person who picks Cosmic on their laptop sees Cosmic on their phone. 17b kept the choice in the
browser; this part saves it with the person.

## 2. What was built

- **`GET` and `PUT /appearance/me`** in the identity module: the person's theme (absent until they choose) and every
  theme there is. Only one's own, like `/notificationPreference/me`. A theme the catalog does not have is refused as
  `invalid-request` with a field problem at `/theme`.
- **`ThemeCatalog`** reads the theme ids from `themes/themes.json` on the classpath, a copy of
  `contracts/themes/themes.json`; `ThemeCatalogTest` fails when they differ.
- **Kept per person** behind `AppearanceRepository`: in memory by default, PostgreSQL on the `postgres` profile
  (`V19__appearance.sql`, with the tenant rule every table has since V14). Both adapters pass one contract test.
- `/appearance` needs a signed in person, and the penetration test checks it with nobody signed in.
- **In `@armature/core`:** `AppearanceClient`, `HostSync.appearance()`, and `reconcileAppearance`: once signed in, the
  saved theme wins; with none saved, the browser's own choice is saved for the person; a failure keeps the browser's
  theme.
- **Both hosts** reconcile when the session is found, and save each new choice as it is made.
- The OpenAPI description has the new paths, the *Appearance* tag, and `AppearanceRequest`.

## 3. Diagrams changed

None: the identity module gains a resource and keeps its dependencies.

## 4. Decisions

- **In the identity module,** next to users and roles, rather than a new module: it is a fact about a person, and a
  new module would need its own place in the C4 and module views for one table.
- **No `.http` walkthrough:** the resource is two requests, and `AppearanceApiTest` covers them.
- **The saved theme wins over the browser's** when they differ, as the plan says: it is the newest choice the person
  made anywhere.

## 5. Evidence

- Backend: `AppearanceApiTest`, `ThemeCatalogTest`, the repository contract for both adapters, and
  `RestPenetrationTest`'s list of protected resources.
- `@armature/core`: 220 tests pass, 4 new in `theme/appearance-client.test.ts`. Both hosts build.
- Conformance: `theme.spec.ts` adds a saved theme reaching a new browser, and a new choice being saved.

## 6. Not done and why

- An organization default theme: not in this plan (SPEC-INC-17, question 4).

## 7. Next part's entry criteria

None.
