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
  // Where the toolbar's Help opens: the guides site (docs/site), here as `npm start` serves it. A deployment
  // sets VITE_HELP_URL to where its copy is published.
  helpUrl: import.meta.env.VITE_HELP_URL ?? 'http://localhost:3000/armature/',
};
