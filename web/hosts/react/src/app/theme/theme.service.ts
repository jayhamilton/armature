import { BehaviorSubject, map, type Observable } from 'rxjs';
import { themes, themeStyle, type ThemeDefinition } from '@armature/core';

/** Where this browser keeps the chosen theme's id (SPEC-INC-17). */
const THEME_KEY = 'armatureTheme';
/** Where dark mode was kept before themes; read once, so nobody's look changes when themes arrive. */
const OLD_DARK_KEY = 'isDarkTheme';

/** The theme this browser chose, or the one its old dark mode setting stands for; undefined for the default. */
function storedThemeId(): string | undefined {
  const saved = localStorage.getItem(THEME_KEY);
  if (saved) return saved;
  const dark = localStorage.getItem(OLD_DARK_KEY);
  if (dark === null) return undefined;
  return JSON.parse(dark) ? 'armature-dark' : 'armature-light';
}

/**
 * The theme on screen (SPEC-INC-17). It writes the theme's values onto `<body>` as the `--app-*` variables every
 * component draws with (they win over look.css, which stays as the first paint), names it in `data-theme`, and keeps
 * `dark-theme` on `<body>` in step with its mode for the rules and pictures that follow dark mode.
 */
class ThemeServiceImpl {
  private themeSubject = new BehaviorSubject<ThemeDefinition>(themes.themeOf(storedThemeId()));
  theme$: Observable<ThemeDefinition> = this.themeSubject.asObservable();
  isDark$: Observable<boolean> = this.theme$.pipe(map((theme) => theme.mode === 'dark'));

  constructor() {
    this.apply(this.themeSubject.value);
  }

  get theme(): ThemeDefinition {
    return this.themeSubject.value;
  }

  get isDark(): boolean {
    return this.themeSubject.value.mode === 'dark';
  }

  /** Every theme a person can choose. */
  all(): readonly ThemeDefinition[] {
    return themes.all();
  }

  setTheme(id: string) {
    const theme = themes.themeOf(id);
    localStorage.setItem(THEME_KEY, theme.id);
    this.themeSubject.next(theme);
    this.apply(theme);
  }

  private apply(theme: ThemeDefinition) {
    const body = document.body;
    for (const [name, value] of Object.entries(themeStyle(theme))) body.style.setProperty(name, value);
    body.dataset['theme'] = theme.id;
    document.documentElement.dataset['theme'] = theme.id;
    body.classList.toggle('dark-theme', theme.mode === 'dark');
  }
}

export const themeService = new ThemeServiceImpl();
