# The user guide's pictures

`screenshots.capture.ts` drives the React host against the demo backend and saves the pictures the user guide shows
in [`docs/help/images`](../../../docs/help/images). Run it again when a screen it shows changes. It is not part of
the conformance suite and no workflow runs it: it writes files, which a person looks at before committing them.

Everything on screen is real: the demo's people sign in, the board the assistant proposes is applied, the dataset
reads the billing service, and the sync conflict happens. Only the assistant's words are scripted, so no language
model is needed. The answer it shows comes from Armature's own `answer_with_gadget` tool ([`support/mcp.ts`](../support/mcp.ts)).

## Taking them again

Use a backend of its own, started fresh each time: the pictures show the boards of Alice, and the run makes some.

1. Start the backend: `cd backend && ARMATURE_ISSUER=http://localhost:8097 SERVER_PORT=8097 ./mvnw spring-boot:run`
2. Build and serve the React host: `cd web/hosts/react && npm run build && ARMATURE_BACKEND_URL=http://localhost:8097 npx vite preview --port 4173`
3. Take them: `cd web/conformance && ARMATURE_E2E_BACKEND=http://localhost:8097 npm run guide:pictures`
4. Look at each changed picture, then commit it.

## Adding one

Add it to the test that has the screen open, with `picture(page, 'name', { ring: [control] })`: `ring` marks the
control the step is about. Then show it in the page, with a description of what it shows for people who cannot see
it, as [Pictures](../../../docs/help/README.md#pictures) says.
