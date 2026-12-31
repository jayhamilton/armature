# The documentation's pictures

`screenshots.capture.ts` drives the React host against the demo backend and saves the pictures the user guide shows
in [`docs/help/images`](../../../docs/help/images). `mcp-apps.capture.ts`, which `npm run guide:pictures` runs too, saves
the one picture that cannot come from a host: Armature's chart view inside an illustrated AI app's conversation, drawn from
the backend's real `present_chart` answer and `ui://armature/charts.html` view. `readme.capture.ts` saves the pictures in the hosts' READMEs, in
[`web/hosts/react/documentation`](../../hosts/react/documentation) and
[`web/hosts/angular/documentation`](../../hosts/angular/documentation), from the host that `ARMATURE_GUIDE_HOST`
names (`react` or `angular`). Run them again when a screen they show changes. They are not part of the conformance
suite: they write files, which a person looks at before committing them.

Every picture shows the app in the Report theme, the default: the hosts keep that choice in the browser, and the
backend's sign in form follows the device's setting, light like Report. [`support.ts`](support.ts) sets both.

The [Doc pictures](../../../.github/workflows/doc-pictures.yml) workflow takes all of them on a runner and keeps them
as an artifact of the run, with the Angular README's and the main README's moving pictures made from videos. Run it from the Actions tab,
or push a branch named `pictures/<anything>`, then look at the pictures and commit the ones that changed.

Everything on screen is real: the demo's people sign in, the board the assistant proposes is applied, the dataset
reads the billing service, and the sync conflict happens. Only the assistant's words are scripted, so no language
model is needed. The answer it shows comes from Armature's own `answer_with_gadget` tool ([`support/mcp.ts`](../support/mcp.ts)).

## Taking them again

Use a backend of its own, started fresh each time: the pictures show the boards of Alice, and the run makes some.

1. Start the backend: `cd backend && ARMATURE_ISSUER=http://localhost:8097 SERVER_PORT=8097 ./mvnw spring-boot:run`
2. Build and serve the React host: `cd web/hosts/react && npm run build && ARMATURE_BACKEND_URL=http://localhost:8097 npx vite preview --port 4173`
3. Take them: `cd web/conformance && ARMATURE_E2E_BACKEND=http://localhost:8097 npm run guide:pictures`
4. Look at each changed picture, then commit it.

For a README's pictures, start a fresh backend again, serve the host (the Angular one with `npx ng serve`, on port
4300), and run `npm run readme:pictures` with `ARMATURE_GUIDE_HOST` and `ARMATURE_HOST_URL` set to that host. The
Angular README's moving picture comes out as a video in `quick-start-video`; the workflow shows how it becomes
`quick-start.gif`.

The main README opens with the user guide's landing animation, recorded by `landing.capture.ts` in the light and the
dark theme. It needs no backend: build and serve the guides site (`cd docs/site && npm run build && npm run serve`),
then run `npm run landing:pictures` here. The videos come out in `docs/readme/landing-video`, each with the second its
first question starts, the second it ends, and the stage's box; the workflow's landing job shows how they become
`docs/readme/landing-light.gif` and `landing-dark.gif`. Record them again when the landing page's hero changes.

## Adding one

Add it to the test that has the screen open, with `picture(page, 'name', { ring: [control] })`: `ring` marks the
control the step is about. Then show it in the page, with a description of what it shows for people who cannot see
it, as [Pictures](../../../docs/help/README.md#pictures) says.
