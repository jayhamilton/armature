// Ported from armature-ui's src/environments/environment.ts. Angular used
// build-time fileReplacements for a prod variant; Vite's equivalent is
// import.meta.env, but nothing here yet needs a per-build override, so this
// stays a single plain object.
export const environment = {
  production: false,
  apihost: 'http://localhost:8080',
  imageAPI: '/image',
  loginAPI: '/login',
  userAPI: '/user',
  eventAPI: '/event',
  sessionToken: 'API_KEY',
  demo: true,
  applicationTitle: 'Armature',
  // Shown beside the title in the top bar, under it on the sign in page, and in the browser tab. Can be changed or
  // cleared in Settings, Application tab.
  applicationSubtitle: 'A dynamic genai dashboard framework',
  // Where the toolbar's Help opens: the guides site (docs/site), as main publishes it. Set VITE_HELP_URL to open
  // another copy, such as the one `npm start` serves there: http://localhost:3000/armature/
  helpUrl: import.meta.env.VITE_HELP_URL ?? 'https://jayhamilton.github.io/armature/',
};
