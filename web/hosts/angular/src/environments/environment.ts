// This file can be replaced during build by using the `fileReplacements` array.
// `ng build` replaces `environment.ts` with `environment.prod.ts`.
// The list of file replacements can be found in `angular.json`.

/** Replaced while building, when a configuration in angular.json defines it. */
declare const HELP_URL: string | undefined;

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
  // Where the toolbar's Help opens: the guides site (docs/site), as main publishes it. The local-help
  // configuration (angular.json) opens the copy `npm start` serves there: ng serve --configuration local-help
  helpUrl: typeof HELP_URL === 'string' ? HELP_URL : 'https://jayhamilton.github.io/armature/'
};


/*
 * For easier debugging in development mode, you can import the following file
 * to ignore zone related error stack frames such as `zone.run`, `zoneDelegate.invokeTask`.
 *
 * This import should be commented out in production mode because it will have a negative impact
 * on performance if an error is thrown.
 */
// import 'zone.js/plugins/zone-error';  // Included with Angular CLI.
