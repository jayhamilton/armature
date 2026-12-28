import Button from '@mui/material/Button';
import Dialog from '@mui/material/Dialog';
import DialogActions from '@mui/material/DialogActions';
import DialogContent from '@mui/material/DialogContent';
import DialogTitle from '@mui/material/DialogTitle';
import type { ThemeDefinition } from '@armature/core';
import { useObservableValue } from 'src/lib/useObservable';
import { MatIcon } from '../shared/mat-icon/MatIcon';
import { themeService } from './theme.service';

/** A small picture of a theme, drawn in its own values: its page, its top bar, and its first three chart colors. */
function Preview({ theme }: { theme: ThemeDefinition }) {
  const t = theme.tokens;
  return (
    <span className="appearance-preview" style={{ background: t['background'] }} aria-hidden="true">
      <span className="appearance-preview-bar" style={{ background: t['bar'], boxShadow: `0 1px 0 ${t['border']}` }} />
      <span className="appearance-preview-colors">
        {[t['subject-1'], t['subject-2'], t['subject-3']].map((color) => (
          <span key={color} style={{ background: color }} />
        ))}
      </span>
    </span>
  );
}

/**
 * Appearance (SPEC-INC-17): one theme for the whole app, chosen from the account menu. A theme takes effect as soon as
 * it is picked, so the person sees it before closing the dialog.
 */
export function AppearanceDialog({ open, onClose }: { open: boolean; onClose: () => void }) {
  const current = useObservableValue(themeService.theme$, () => themeService.theme);
  return (
    <Dialog open={open} onClose={onClose} maxWidth="xs" fullWidth aria-labelledby="appearance-title">
      <DialogTitle id="appearance-title">Appearance</DialogTitle>
      <DialogContent>
        <p className="appearance-intro">Your theme, for every board you open.</p>
        <div className="appearance-themes" role="radiogroup" aria-label="Theme">
          {themeService.all().map((theme) => {
            const chosen = theme.id === current.id;
            return (
              <button
                key={theme.id}
                type="button"
                role="radio"
                aria-checked={chosen}
                className="appearance-theme"
                onClick={() => themeService.setTheme(theme.id)}
              >
                <Preview theme={theme} />
                <span className="appearance-words">
                  <span className="appearance-name">{theme.displayName}</span>
                  <span className="appearance-description">{theme.description}</span>
                </span>
                {chosen && <MatIcon className="appearance-check">check</MatIcon>}
              </button>
            );
          })}
        </div>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Close</Button>
      </DialogActions>
    </Dialog>
  );
}
