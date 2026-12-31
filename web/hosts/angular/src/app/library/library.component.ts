import {
  AfterViewInit,
  Component,
  OnDestroy,
  OnInit,
  QueryList,
  ViewChildren,
  ChangeDetectionStrategy,
  ChangeDetectorRef,
  Input,
  effect
} from '@angular/core';
import { EventService } from '../eventservice/event.service';
import { IGadget } from '../gadgets/common/gadget-common/gadget-base/gadget.model';
import { LibraryService, libraryKeyOf } from './library.service';
import { SyncController } from '../board/sync-controller.service';
import { AppConfigService } from '../app-config/app-config.service';
import { CdkVirtualScrollViewport, CdkFixedSizeVirtualScroll, CdkVirtualForOf } from '@angular/cdk/scrolling';
import { MatCard, MatCardHeader, MatCardAvatar, MatCardTitle, MatCardSubtitle } from '@angular/material/card';
import { sentenceTitle } from '@armature/core';
import { MatIconButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import { MatTooltip } from '@angular/material/tooltip';
import { Subscription } from 'rxjs';

@Component({
    selector: 'app-library',
    templateUrl: './library.component.html',
    styleUrls: ['./library.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [CdkVirtualScrollViewport, CdkFixedSizeVirtualScroll, CdkVirtualForOf, MatCard, MatCardHeader, MatCardAvatar, MatCardTitle, MatCardSubtitle, MatIcon, MatIconButton, MatTooltip]
})
export class LibraryComponent implements OnInit, AfterViewInit, OnDestroy {
  // QueryList rather than a single @ViewChild: the virtual-scroll viewport only
  // exists in the DOM in the expanded (non-collapsed) template branch, so it's
  // created and destroyed as the panel toggles, not just once at startup - see
  // observeViewport() below for why that matters.
  @ViewChildren(CdkVirtualScrollViewport) viewportQuery!: QueryList<CdkVirtualScrollViewport>;
  private resizeObserver?: ResizeObserver;
  private viewportQuerySub?: Subscription;
  private collapsedSub?: Subscription;
  collapsed = false;
  /** A library title as a sentence, "Bar chart" (SPEC-INC-21, 21b). */
  readonly sentenceTitle = sentenceTitle;
  constructor(
    private libraryService: LibraryService,
    private eventService: EventService,
    private appConfigService: AppConfigService,
    private syncController: SyncController,
    private changeDetectorRef: ChangeDetectorRef
  ) {
    // What capabilities contribute comes and goes on the server, so it is read again when the person
    // signs in or out, and each time the panel opens (INC-06d).
    effect(() => {
      this.syncController.view();
      this.readContributed();
    });
  }

  /** Whether the panel is open; opening it reads the contributed types again. */
  @Input() set open(open: boolean) {
    if (open) this.readContributed();
  }

  readonly keyOf = libraryKeyOf;
  readonly trackByKey = (_index: number, gadget: IGadget) => libraryKeyOf(gadget);
  library!: IGadget[];
  private builtIn: IGadget[] = [];
  private contributed: IGadget[] = [];
  ngOnInit(): void {
    this.getLibrary();
    this.collapsedSub = this.appConfigService.libraryPanelCollapsed$.subscribe((value) => {
      this.collapsed = value;
    });
  }

  ngAfterViewInit(): void {
    this.observeViewport();
    // The viewport only exists while the panel is expanded, so it's created
    // fresh (as a new element) each time the panel toggles out of collapsed
    // mode - re-attach the resize observer whenever that happens, not just
    // once at startup, or expanding a panel that started collapsed would
    // silently lose this workaround.
    this.viewportQuerySub = this.viewportQuery.changes.subscribe(() => this.observeViewport());
  }

  /**
   * CdkVirtualScrollViewport measures its container once when it's created.
   * This panel lives inside a mat-drawer that animates open from 0 width, so
   * that initial measurement is stale/undersized — it silently renders only
   * enough items to fill that small initial size (e.g. 2 of 6) even though
   * there's plenty of room once the drawer finishes opening. Re-measure
   * whenever the panel's actual size changes.
   */
  private observeViewport(): void {
    this.resizeObserver?.disconnect();
    const viewport = this.viewportQuery.first;
    if (!viewport) return;
    this.resizeObserver = new ResizeObserver(() => {
      viewport.checkViewportSize();
    });
    this.resizeObserver.observe(viewport.elementRef.nativeElement);
  }

  ngOnDestroy(): void {
    this.resizeObserver?.disconnect();
    this.viewportQuerySub?.unsubscribe();
    this.collapsedSub?.unsubscribe();
  }

  getLibrary() {
    this.libraryService.getLibrary().subscribe((libraryData) => {
      this.builtIn = libraryData;
      this.show();
    });
  }

  private readContributed(): void {
    void this.libraryService.contributedTypes().then((types) => {
      this.contributed = types;
      this.show();
    });
  }

  private show(): void {
    this.library = [...this.builtIn, ...this.contributed].sort((a, b) => a.title.localeCompare(b.title));
    this.changeDetectorRef.markForCheck();
  }

  private lastAddTime = 0;

  addGadget(gadgetData: IGadget) {
    const now = Date.now();
    if (now - this.lastAddTime < 1000) return;
    this.lastAddTime = now;
    this.eventService.emitLibraryAddGadgetEvent({ data: gadgetData });
  }

  close() {
    this.eventService.emitCloseLibraryPanelEvent();
  }

  toggleCollapsed() {
    this.appConfigService.toggleLibraryPanelCollapsed();
  }
}
