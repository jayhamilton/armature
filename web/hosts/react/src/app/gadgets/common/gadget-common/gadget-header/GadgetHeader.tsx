import { useEffect, useRef, useState } from 'react';
import IconButton from '@mui/material/IconButton';
import Tooltip from '@mui/material/Tooltip';
import { animationService } from 'src/app/animation/animation.service';
import { boardService } from 'src/app/board/board.service';
import { eventService } from 'src/app/eventservice/event.service';
import { useObservableValue } from 'src/lib/useObservable';
import { useEventEffect } from 'src/lib/useEventEffect';
import { ConfirmDialog } from 'src/app/shared/confirm-dialog/ConfirmDialog';
import { MatIcon } from 'src/app/shared/mat-icon/MatIcon';
import { TuneTwoRailIcon } from 'src/app/shared/icons/TuneTwoRailIcon';
import { useDragHandle } from 'src/app/board/DragHandleContext';
import { useGadgetMove } from 'src/app/board/GadgetMoveContext';
import { withCardSettings, type CommandLink } from '@armature/core';
import { showReadings, toggleFull } from '@armature/elements';
import { CommandMenu } from '../command-menu/CommandMenu';
import type { IPropertyPage } from '../gadget-base/gadget.model';


/**
 * Look prototype: the library's own subtitles name the kind of gadget ("Vertical bar chart"). On a board they say nothing a
 * reader needs, so a card shows only a subtitle a person wrote.
 */
const TYPE_SUBTITLES = new Set([
  'Vertical bar chart', 'Multi-series area chart', 'Proportional data chart', 'X/Y/size scatter chart', 'KPI metric cards',
  'Multi-series line chart', 'Tabular data', 'Single metric', 'Markdown text block', 'YouTube video player', 'unDraw illustration',
]);

export interface GadgetHeaderProps {
  title: string;
  subtitle: string;
  iconpath: string;
  inConfig: boolean;
  onToggleConfigMode: () => void;
  gadgetInstanceId: number;
  gadgetPropertyPages: IPropertyPage[];
  gadgetType: string;
  propertyChangeCallback: ((propertiesJSON: string) => void) | null;
  /** Slug matching a file under docs/help/gadgets/<helpTopic>.md (copied to public/assets/help), rendered in the help panel. */
  helpTopic?: string;
  /** The commands the gadget offers now (INC-06d), shown as a menu when there are any. */
  commands?: readonly CommandLink[];
  onRemove: () => void;
}

/**
 * Ported from armature-ui's GadgetHeaderComponent. `inConfig` is owned by
 * the calling gadget component (as React state) rather than by this
 * component itself, matching the original's [inConfig] Input /
 * (toggleConfigModeEvent) Output binding pair.
 */
export function GadgetHeader({
  title,
  subtitle,
  iconpath,
  inConfig,
  onToggleConfigMode,
  gadgetInstanceId,
  gadgetPropertyPages,
  gadgetType,
  propertyChangeCallback,
  helpTopic = '',
  commands = [],
  onRemove,
}: GadgetHeaderProps) {
  const [commandOutcome, setCommandOutcome] = useState('');
  const [menuLabel, setMenuLabel] = useState(inConfig ? 'Exit Configuration' : 'Configure');
  const locked = useObservableValue(boardService.locked$, () => boardService.isLocked());
  const [confirmOpen, setConfirmOpen] = useState(false);
  const headerRef = useRef<HTMLDivElement>(null);
  const dragHandle = useDragHandle();
  const gadgetMove = useGadgetMove();
  const [full, setFull] = useState(false);
  useEffect(() => (headerRef.current ? showReadings(headerRef.current) : undefined), []);
  const isMoving = gadgetMove?.movingId === gadgetInstanceId;
  const setHeaderRef = (element: HTMLDivElement | null) => {
    headerRef.current = element;
    dragHandle?.setActivatorNodeRef(element);
  };

  // The panel can close for reasons other than this gadget's own menu (its
  // close button, backdrop click, escape key, or opening another side
  // panel) — this is the single place that keeps inConfig in sync with the
  // panel actually being closed.
  useEventEffect(eventService.listenForConfigPanelClosedEvent(), (event) => {
    if (inConfig && event.data.instanceId === gadgetInstanceId) {
      setMenuLabel('Configure');
      onToggleConfigMode();
    }
  });

  // One gadget is configured at a time, since the panel shows one gadget's settings. When another gadget opens the
  // panel, this one leaves configuration mode, its ring, tint and tag going with it. The panel stays open for the
  // other gadget, so this asks for no close. What was typed here is kept: the panel saves each change as it is made.
  useEventEffect(eventService.listenForOpenConfigPanelEvent(), (event) => {
    if (inConfig && event.data.instanceId !== gadgetInstanceId) {
      setMenuLabel('Configure');
      onToggleConfigMode();
    }
  });

  // Locking mid-edit shouldn't leave a gadget stuck in configuration mode
  // with no menu item left to exit it — force it closed the moment the
  // board locks.
  useEffect(() => {
    if (locked && inConfig) {
      toggleConfigMode();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [locked]);

  // Gadgets already placed on a board before the icon field switched from an
  // image path to a Material icon ligature name still have the old path
  // persisted in their saved instance data. Rendering a path string as an
  // icon ligature shows nothing usable, so fall back to a generic icon for
  // anything that doesn't look like a plain ligature name.
  const displayIcon = !iconpath || /[/.]/.test(iconpath) ? 'widgets' : iconpath;

  function toggleConfigMode() {
    const next = menuLabel === 'Configure' ? 'Exit Configuration' : 'Configure';
    setMenuLabel(next);
    if (next === 'Configure') {
      eventService.emitBoardGadgetPropertyChangeEvent();
    }
    onToggleConfigMode();

    if (next === 'Exit Configuration') {
      // Just entered config mode — open the side panel.
      eventService.emitOpenConfigPanelEvent({
        data: {
          title,
          instanceId: gadgetInstanceId,
          // With the card's own settings, which a gadget kept from before them lacks.
          propertyPages: withCardSettings(gadgetPropertyPages),
          gadgetType,
          propertyChangeCallback,
        },
      });
    } else {
      // Just exited config mode via this gadget's own menu — close it.
      eventService.emitCloseConfigPanelEvent();
    }
  }

  function toggleFullSize() {
    const card = headerRef.current?.closest<HTMLElement>('.gadget-card');
    if (card) toggleFull(card, (moved, change) => animationService.moveCard(moved, change), setFull);
  }

  function openHelp() {
    eventService.emitOpenHelpPanelEvent({ data: { title, helpTopic } });
  }

  function requestRemove() {
    setConfirmOpen(true);
  }

  async function confirmRemove() {
    setConfirmOpen(false);
    // Every gadget renders its header inside its own card, so this is the
    // one place that can fade the whole card out for all gadget types
    // without touching each gadget component.
    const card = headerRef.current?.closest('.MuiCard-root') as HTMLElement | null;
    if (!card) {
      onRemove();
      return;
    }
    await animationService.gadgetLeave(card);
    onRemove();
  }

  return (
    <>
      <div
        ref={setHeaderRef}
        {...dragHandle?.listeners}
        className={['gadget-header', !locked && 'move-cursor', commands.length > 0 && !locked ? 'has-commands' : '', inConfig && 'in-config']
          .filter(Boolean)
          .join(' ')}
      >
        {!locked && gadgetMove && (
          // Drags like the rest of the header; from the keyboard, or a screen reader, it picks the gadget up.
          <button
            type="button"
            className="gadget-handle"
            aria-label={`Move ${title}`}
            aria-pressed={isMoving}
            aria-describedby={gadgetMove.instructionsId}
            onClick={(event) => event.detail === 0 && gadgetMove.toggle(gadgetInstanceId, title)}
            onKeyDown={gadgetMove.onKeyDown}
            onBlur={() => isMoving && gadgetMove.cancel()}
          >
            <MatIcon className="gadget-icon">{displayIcon}</MatIcon>
          </button>
        )}
        <div className="gadget-titles">
          <div className="gadget-title-line">
            <h2 className="gadget-title">{title}</h2>
            {inConfig && <span className="config-mode-indicator">Configuring</span>}
          </div>
          {subtitle && !TYPE_SUBTITLES.has(subtitle) && <p className="gadget-subtitle">{subtitle}</p>}
        </div>
        <span className="gadget-reading" aria-hidden="true" />
        <div className={inConfig || full ? 'gadget-actions in-use' : 'gadget-actions'}>
          <Tooltip title={full ? '' : 'Full size'}>
            <IconButton
              className="full-button"
              aria-label={full ? `Close ${title}` : `Open ${title} full size`}
              aria-expanded={full}
              onClick={toggleFullSize}
            >
              <MatIcon>{full ? 'close_fullscreen' : 'open_in_full'}</MatIcon>
            </IconButton>
          </Tooltip>
          {!locked && (
            <>
              <CommandMenu commands={commands} onOutcome={setCommandOutcome} />
              <Tooltip title="Help">
                <IconButton aria-label="Help" onClick={openHelp}>
                  <MatIcon>help_outline</MatIcon>
                </IconButton>
              </Tooltip>
              <Tooltip title={menuLabel}>
                <IconButton aria-label={menuLabel} onClick={toggleConfigMode}>
                  <TuneTwoRailIcon />
                </IconButton>
              </Tooltip>
              <Tooltip title="Remove">
                <IconButton className="remove-button" aria-label="Remove" onClick={requestRemove}>
                  <MatIcon>close</MatIcon>
                </IconButton>
              </Tooltip>
            </>
          )}
        </div>
      </div>
      {commandOutcome && (
        <div className="command-outcome" role="status" data-testid="command-outcome">
          {commandOutcome}
        </div>
      )}

      <ConfirmDialog
        open={confirmOpen}
        data={{
          title: 'Remove Gadget',
          message: `Remove "${title}" from the dashboard?`,
          confirmLabel: 'Remove',
        }}
        onConfirm={confirmRemove}
        onCancel={() => setConfirmOpen(false)}
      />
    </>
  );
}
