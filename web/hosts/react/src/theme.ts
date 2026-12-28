import { createTheme, type Theme } from '@mui/material/styles';

/**
 * MUI's side of Armature's look (INC-16a). The values are the ones in web/hosts/look.css, written out because MUI
 * computes its hover and disabled shades from them and cannot do that with a CSS variable: change them together.
 */
export function getTheme(isDark: boolean): Theme {
  return createTheme({
    palette: {
      mode: isDark ? 'dark' : 'light',
      primary: isDark ? { main: '#6db1ff', contrastText: '#0f1c28' } : { main: '#1a6fe0', contrastText: '#fff' },
      secondary: { main: isDark ? '#d29bf7' : '#9345c4' },
      error: isDark ? { main: '#ffb4ab', contrastText: '#4a1613' } : { main: '#b3261e', contrastText: '#fff' },
      background: isDark ? { default: '#111314', paper: '#191c1d' } : { default: '#f6f6f5', paper: '#fff' },
      text: isDark ? { primary: '#eceeee', secondary: '#9aa1a4' } : { primary: '#17191a', secondary: '#62686b' },
      divider: isDark ? '#2a2e30' : '#e3e4e3',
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
