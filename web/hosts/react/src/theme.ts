import { createTheme, type Theme } from '@mui/material/styles';
import type { ThemeDefinition } from '@armature/core';

/**
 * MUI's side of the theme on screen (INC-16a, SPEC-INC-17). MUI computes its hover and disabled shades from these
 * values and cannot do that with a CSS variable, so they are read from the theme itself. Errors keep one color per
 * mode, as in web/hosts/look.css: no theme changes what an error looks like.
 */
export function getTheme(theme: ThemeDefinition): Theme {
  const t = theme.tokens;
  const isDark = theme.mode === 'dark';
  return createTheme({
    palette: {
      mode: theme.mode,
      primary: { main: t['brand'], contrastText: t['brand-contrast'] },
      secondary: { main: t['subject-3'] },
      error: isDark ? { main: '#ffb4ab', contrastText: '#4a1613' } : { main: '#b3261e', contrastText: '#fff' },
      background: { default: t['background'], paper: t['surface'] },
      text: { primary: t['text'], secondary: t['text-secondary'] },
      divider: t['border'],
    },
    shape: { borderRadius: 7 },
    typography: {
      fontFamily: 'var(--app-font)',
      button: { fontSize: '0.9375rem', fontWeight: 500, textTransform: 'none' },
    },
    components: {
      // MUI lightens every raised surface in the dark; Armature's surfaces are one color, told apart by a line.
      MuiPaper: { styleOverrides: { root: { backgroundImage: 'none' } } },
      MuiDialog: { styleOverrides: { paper: { borderRadius: 12 } } },
      MuiMenu: { styleOverrides: { paper: { border: '1px solid var(--app-border)', borderRadius: 10 } } },
      MuiButton: { styleOverrides: { textPrimary: { color: 'inherit' } } },
      MuiTooltip: { styleOverrides: { tooltip: { fontSize: '0.8125rem' } } },
    },
  });
}
