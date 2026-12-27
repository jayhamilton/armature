/** Replaced while building, when a configuration in angular.json defines it. */
declare const HELP_URL: string | undefined;

export const environment = {
  production: true,
  apihost: 'http://localhost:8080',
  imageAPI: '/image',
  loginAPI: '/login',
  userAPI: '/user',
  eventAPI: '/event',
  sessionToken: 'API_KEY',
  demo: true,
  applicationTitle:'Armature',
  // Where the toolbar's Help opens: the guides site (docs/site), as main publishes it. The local-help
  // configuration (angular.json) opens the copy `npm start` serves there: ng serve --configuration local-help
  helpUrl: typeof HELP_URL === 'string' ? HELP_URL : 'https://jayhamilton.github.io/armature/'
};
