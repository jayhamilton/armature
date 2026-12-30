import { BehaviorSubject, type Observable } from 'rxjs';
import { environment } from 'src/environments/environment';

/**
 * Holds application-level (not board-level) configuration: the application
 * title and subtitle shown in the toolbar, on the sign in page and in the
 * browser tab, and a few look settings.
 *
 * Follows the same conventions as ThemeService: a BehaviorSubject so
 * subscribers get the current value on subscribe, persisted to
 * localStorage under a plain string key. environment.applicationTitle and
 * environment.applicationSubtitle are the defaults when nothing has been
 * saved yet.
 */
class AppConfigServiceImpl {
  private readonly APP_TITLE_KEY = 'applicationTitle';
  private readonly APP_SUBTITLE_KEY = 'applicationSubtitle';
  private readonly CARD_TRANSPARENT_KEY = 'cardBackgroundTransparent';
  private readonly LIBRARY_COLLAPSED_KEY = 'libraryPanelCollapsed';

  private appTitleSubject = new BehaviorSubject<string>(this.getStoredTitle());
  appTitle$: Observable<string> = this.appTitleSubject.asObservable();

  // An empty subtitle is kept as empty: clearing it hides it. Only Reset to default brings the built-in one back.
  private appSubtitleSubject = new BehaviorSubject<string>(this.getStoredSubtitle());
  appSubtitle$: Observable<string> = this.appSubtitleSubject.asObservable();

  private cardBackgroundTransparentSubject = new BehaviorSubject<boolean>(
    this.getStoredCardBackgroundTransparent()
  );
  cardBackgroundTransparent$: Observable<boolean> =
    this.cardBackgroundTransparentSubject.asObservable();

  private libraryPanelCollapsedSubject = new BehaviorSubject<boolean>(
    this.getStoredLibraryPanelCollapsed()
  );
  libraryPanelCollapsed$: Observable<boolean> = this.libraryPanelCollapsedSubject.asObservable();

  constructor() {
    this.applyCardBackgroundTransparent(this.cardBackgroundTransparentSubject.value);
    this.applyDocumentTitle();
  }

  get appTitle(): string {
    return this.appTitleSubject.value;
  }

  setAppTitle(title: string) {
    const next = (title || '').trim() || environment.applicationTitle;
    localStorage.setItem(this.APP_TITLE_KEY, next);
    this.appTitleSubject.next(next);
    this.applyDocumentTitle();
  }

  resetAppTitle() {
    localStorage.removeItem(this.APP_TITLE_KEY);
    this.appTitleSubject.next(environment.applicationTitle);
    this.applyDocumentTitle();
  }

  get appSubtitle(): string {
    return this.appSubtitleSubject.value;
  }

  setAppSubtitle(subtitle: string) {
    const next = (subtitle || '').trim();
    localStorage.setItem(this.APP_SUBTITLE_KEY, next);
    this.appSubtitleSubject.next(next);
    this.applyDocumentTitle();
  }

  resetAppSubtitle() {
    localStorage.removeItem(this.APP_SUBTITLE_KEY);
    this.appSubtitleSubject.next(environment.applicationSubtitle);
    this.applyDocumentTitle();
  }

  get cardBackgroundTransparent(): boolean {
    return this.cardBackgroundTransparentSubject.value;
  }

  setCardBackgroundTransparent(value: boolean) {
    localStorage.setItem(this.CARD_TRANSPARENT_KEY, JSON.stringify(value));
    this.cardBackgroundTransparentSubject.next(value);
    this.applyCardBackgroundTransparent(value);
  }

  get libraryPanelCollapsed(): boolean {
    return this.libraryPanelCollapsedSubject.value;
  }

  setLibraryPanelCollapsed(value: boolean) {
    localStorage.setItem(this.LIBRARY_COLLAPSED_KEY, JSON.stringify(value));
    this.libraryPanelCollapsedSubject.next(value);
  }

  toggleLibraryPanelCollapsed() {
    this.setLibraryPanelCollapsed(!this.libraryPanelCollapsed);
  }

  private getStoredTitle(): string {
    const stored = localStorage.getItem(this.APP_TITLE_KEY);
    return stored != null && stored.trim() !== '' ? stored : environment.applicationTitle;
  }

  private getStoredSubtitle(): string {
    const stored = localStorage.getItem(this.APP_SUBTITLE_KEY);
    return stored != null ? stored : environment.applicationSubtitle;
  }

  private getStoredCardBackgroundTransparent(): boolean {
    const stored = localStorage.getItem(this.CARD_TRANSPARENT_KEY);
    return stored != null ? JSON.parse(stored) : false;
  }

  private getStoredLibraryPanelCollapsed(): boolean {
    const stored = localStorage.getItem(this.LIBRARY_COLLAPSED_KEY);
    return stored != null ? JSON.parse(stored) : false;
  }

  // The browser tab reads "Title · Subtitle", or the title alone when the subtitle is cleared.
  private applyDocumentTitle() {
    const subtitle = this.appSubtitleSubject.value;
    document.title = subtitle ? `${this.appTitleSubject.value} · ${subtitle}` : this.appTitleSubject.value;
  }

  // Toggled on <body>, same pattern as ThemeService's dark-theme class.
  private applyCardBackgroundTransparent(value: boolean) {
    document.body.classList.toggle('transparent-cards', value);
  }
}

export const appConfigService = new AppConfigServiceImpl();
