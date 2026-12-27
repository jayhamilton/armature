import type { ReactNode } from 'react';
import Button from '@mui/material/Button';
import type { GadgetDataState } from '@armature/core';
import './GadgetDataNotice.css';

/**
 * The gadget, or what is said about its data source when there is nothing to draw (INC-14a). When the last read
 * failed but an earlier one did not, the gadget keeps its values and a line under it says that they are old.
 */
export function GadgetDataNotice({ state, onRetry, children }: { state: GadgetDataState; onRetry: () => void; children: ReactNode }) {
  const drawn = state.status === 'none' || state.resource !== undefined;
  return (
    <div className="gadget-data">
      {drawn && <div className="gadget-data-body">{children}</div>}
      {state.status === 'loading' && <p className="gadget-data-notice">Reading the data source…</p>}
      {state.status === 'failed' && (
        <div className={drawn ? 'gadget-data-notice gadget-data-stale' : 'gadget-data-notice'} role="status">
          <span>
            {drawn && 'Not up to date. '}
            {state.message}
          </span>
          <Button size="small" onClick={onRetry}>
            Try again
          </Button>
        </div>
      )}
    </div>
  );
}
