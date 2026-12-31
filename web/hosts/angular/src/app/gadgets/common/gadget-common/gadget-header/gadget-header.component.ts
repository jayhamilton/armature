import { Component, ElementRef, EventEmitter, Input, OnInit, OnDestroy, Output, ChangeDetectionStrategy, ChangeDetectorRef } from '@angular/core';
import { MatDialog } from '@angular/material/dialog';
import { Subject } from 'rxjs';
import { takeUntil } from 'rxjs/operators';
import { EventService } from 'src/app/eventservice/event.service';
import { BoardService } from 'src/app/board/board.service';
import { ConfirmDialogComponent } from 'src/app/shared/confirm-dialog/confirm-dialog.component';
import { MatIconButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import { MatTooltip } from '@angular/material/tooltip';
import { MatMenu, MatMenuItem, MatMenuTrigger } from '@angular/material/menu';
import { commandOutcome, shownSubtitle, withCardSettings, type CommandLink } from '@armature/core';
import { showReadings, toggleFull } from '@armature/elements';
import { GadgetMoveService } from 'src/app/board/gadget-move.service';
import { SyncController } from 'src/app/board/sync-controller.service';
import { IPropertyPage } from '../gadget-base/gadget.model';
import { AnimationService } from 'src/app/animation/animation.service';

@Component({
    selector: 'app-gadget-header',
    templateUrl: './gadget-header.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [MatIconButton, MatIcon, MatTooltip, MatMenu, MatMenuItem, MatMenuTrigger]
})
export class GadgetHeaderComponent implements OnInit, OnDestroy {
  @Output() removeEvent: EventEmitter<any> = new EventEmitter();
  @Output() toggleConfigModeEvent: EventEmitter<any> = new EventEmitter();
  @Input() title: string;
  @Input() subtitle: string;

  /** Only a subtitle someone wrote: not the one the gadget's type came with (SPEC-INC-21, 21b). */
  get ownSubtitle(): string {
    return shownSubtitle(this.subtitle, this.gadgetType);
  }
  @Input() iconpath: string;
  @Input() inConfig: boolean;
  @Input() gadgetInstanceId: number = -1;
  @Input() gadgetPropertyPages: IPropertyPage[] = [];
  @Input() gadgetType = '';
  @Input() propertyChangeCallback: ((propertiesJSON: string) => void) | null = null;
  // Slug matching a file under docs/help/gadgets/<helpTopic>.md (copied to
  // src/assets/help at install and build), rendered in the help panel. Set as a literal per gadget component (see its .html),
  // since componentType isn't populated on GadgetBase instances.
  @Input() helpTopic: string = '';
  /** The commands the gadget offers now, from its data's `arm:command` links (INC-06d). */
  @Input() commands: readonly CommandLink[] = [];
  /** How the last command the person ran from this header went. */
  commandOutcome = '';
  runningCommand = false;
  menuLabel = 'Configure';
  locked = false;
  /** Open full size (INC-16c). */
  full = false;
  private destroy$ = new Subject<void>();

  constructor(
    private eventService: EventService,
    private boardService: BoardService,
    private dialog: MatDialog,
    private elementRef: ElementRef<HTMLElement>,
    private animationService: AnimationService,
    private syncController: SyncController,
    private changeDetectorRef: ChangeDetectorRef,
    readonly gadgetMove: GadgetMoveService
  ) {
    this.title = '';
    this.subtitle = '';
    this.iconpath = '';
    this.inConfig = false;
  }

  ngOnInit(): void {
    this.destroy$.subscribe({ complete: showReadings(this.elementRef.nativeElement) });
    if (this.inConfig) {
      this.setMenuLabel();
    }

    // The panel can close for reasons other than this gadget's own menu
    // (its close button, escape key, or opening another
    // side panel) — this is the single place that keeps inConfig in sync
    // with the panel actually being closed. Guarded by inConfig so this
    // doesn't double-toggle when the gadget itself just triggered the close.
    this.eventService.listenForConfigPanelClosedEvent()
      .pipe(takeUntil(this.destroy$))
      .subscribe((event) => {
        if (this.inConfig && event.data.instanceId === this.gadgetInstanceId) {
          this.setMenuLabel();
          this.toggleConfigModeEvent.emit();
        }
      });

    // One gadget is configured at a time, since the panel shows one gadget's settings. When another gadget opens
    // the panel, this one leaves configuration mode, its ring, tint and tag going with it. The panel stays open for
    // the other gadget, so this asks for no close and no board reload. What was typed here is kept: the panel saves
    // each change as it is made, and hands a change still waiting to be sent to this gadget (ConfigPanelComponent).
    this.eventService.listenForOpenConfigPanelEvent()
      .pipe(takeUntil(this.destroy$))
      .subscribe((event) => {
        if (this.inConfig && event.data.instanceId !== this.gadgetInstanceId) {
          this.leaveConfigMode();
        }
      });

    // Locking mid-edit shouldn't leave a gadget stuck in configuration mode
    // with no menu item left to exit it — force it closed the moment the
    // board locks.
    this.boardService.locked$
      .pipe(takeUntil(this.destroy$))
      .subscribe((locked) => {
        this.locked = locked;
        if (locked && this.inConfig) {
          this.toggleConfigMode();
        }
      });
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  /** Picked up with the keyboard (INC-12b). */
  get isMoving(): boolean {
    return this.gadgetMove.moving()?.instanceId === this.gadgetInstanceId;
  }

  // Gadgets already placed on a board before the icon field switched from an
  // image path to a Material icon ligature name still have the old path
  // persisted in their saved instance data (board config doesn't re-read
  // library.json once placed). Rendering a path string as a <mat-icon>
  // ligature shows nothing usable, so fall back to a generic icon for
  // anything that doesn't look like a plain ligature name.
  get displayIcon(): string {
    if (!this.iconpath || /[\/.]/.test(this.iconpath)) {
      return 'widgets';
    }
    return this.iconpath;
  }

  remove() {
    const ref = this.dialog.open(ConfirmDialogComponent, {
      width: '380px',
      data: {
        title: 'Remove Gadget',
        message: `Remove "${this.title}" from the dashboard?`,
        confirmLabel: 'Remove',
      }
    });
    ref.afterClosed().subscribe(confirmed => {
      if (!confirmed) return;

      // Every gadget renders its header inside its own mat-card, so this is
      // the one place that can fade the whole card out for all gadget types
      // without touching each gadget component. Emit once the card is gone
      // so the board doesn't re-render out from under the animation.
      const card = this.elementRef.nativeElement.closest('mat-card') as HTMLElement | null;
      if (!card) {
        this.removeEvent.emit();
        return;
      }
      this.animationService.gadgetLeave(card).then(() => this.removeEvent.emit());
    });
  }

  toggleConfigMode() {
    this.setMenuLabel();
    this.toggleConfigModeEvent.emit();
    if (this.menuLabel === 'Exit Configuration') {
      // Just entered config mode — open the side panel.
      this.eventService.emitOpenConfigPanelEvent({
        data: {
          title: this.title,
          instanceId: this.gadgetInstanceId,
          // With the card's own settings, which a gadget kept from before them lacks.
          propertyPages: withCardSettings(this.gadgetPropertyPages),
          gadgetType: this.gadgetType,
          propertyChangeCallback: this.propertyChangeCallback
        }
      });
    } else {
      // Just exited config mode via this gadget's own menu — close it.
      this.eventService.emitCloseConfigPanelEvent();
    }
  }

  async runCommand(command: CommandLink): Promise<void> {
    this.runningCommand = true;
    try {
      this.commandOutcome = commandOutcome(command, { result: await this.syncController.sync.capabilities().run(command) });
    } catch (error) {
      this.commandOutcome = commandOutcome(command, { error });
    } finally {
      this.runningCommand = false;
      // The command's answer arrives outside any event Angular sees (the app is zoneless).
      this.changeDetectorRef.markForCheck();
    }
  }

  toggleFullSize() {
    const card = this.elementRef.nativeElement.closest<HTMLElement>('.gadget-card');
    if (!card) return;
    toggleFull(card, (moved, change) => this.animationService.moveCard(moved, change), (open) => {
      this.full = open;
      // Escape and a click beside it end outside any event Angular sees (the app is zoneless).
      this.changeDetectorRef.markForCheck();
    });
  }

  openHelp() {
    this.eventService.emitOpenHelpPanelEvent({
      data: { title: this.title, helpTopic: this.helpTopic }
    });
  }

  /** Out of configuration mode because another gadget is now being configured. */
  private leaveConfigMode() {
    this.menuLabel = 'Configure';
    this.toggleConfigModeEvent.emit();
    // The other gadget's click is what Angular sees; this card changes outside it (the app is zoneless).
    this.changeDetectorRef.markForCheck();
  }

  setMenuLabel() {
    if (this.menuLabel === 'Configure') {
      this.menuLabel = 'Exit Configuration';
    } else {
      this.menuLabel = 'Configure';
      this.eventService.emitBoardGadgetPropertyChangeEvent();
    }
  }
}
