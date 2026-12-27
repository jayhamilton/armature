import { fileURLToPath, URL } from 'node:url'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

/**
 * The backend the dev server and `vite preview` pass the board resources and sign in to (INC-01d3).
 * Going through the host's own address keeps the session and CSRF cookies first party, so no CORS
 * credentials are needed (SPEC-INC-01d, decision 7). Only these paths go to the backend; `/login`
 * itself stays the host's page, and the issuer's sign in form is served by the backend's own address.
 * Since INC-03d the assistant's chat and its board compositions go the same way, so the assistant
 * acts as the person signed in, and so do the answers it gives. Since INC-04e a board's event stream does too, so
 * gadgets follow their data.
 */
const backend = process.env.ARMATURE_BACKEND_URL ?? 'http://localhost:8080'
const proxy = Object.fromEntries(
  [
    '^/(board|boardComposition|gadgetInstance|gadgetType|capability|roleAssignment|user|role|eventStream)(/|\\?|$)',
    '^/api/agent/',
    '^/api/endpoints(/|\\?|$)',
    '^/(answer|pinnedAnswer)(/|\\?|$)',
    '^/approvedHost(/|\\?|$)',
    '^/dataset(/|\\?|$)',
    '^/oauth2/authorization/',
    '^/login/oauth2/',
    '^/logout$',
    '^/help/problems/',
    '^/help/capabilities/',
  ].map((path) => [path, { target: backend }])
)

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  resolve: {
    alias: {
      src: fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    port: 4200,
    proxy,
  },
  preview: {
    proxy,
  },
})
