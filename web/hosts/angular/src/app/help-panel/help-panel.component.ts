import { Component, OnInit, OnDestroy, ChangeDetectionStrategy, ChangeDetectorRef, ElementRef, inject } from '@angular/core';
import { findHeading } from '@armature/core';
import { Subject } from 'rxjs';
import { takeUntil } from 'rxjs/operators';
import { EventService } from '../eventservice/event.service';
import { HelpContentService } from './help-content.service';
import { MatIcon } from '@angular/material/icon';
import { MatIconButton } from '@angular/material/button';

export interface IHelpPanelData {
  title: string;
  helpTopic: string;
  /** A section to scroll to, by the id the guides site gives its heading (SPEC-INC-18, 18d). */
  anchor?: string;
}

@Component({
  selector: 'app-help-panel',
  templateUrl: './help-panel.component.html',
  styleUrls: ['./help-panel.component.scss'],
  changeDetection: ChangeDetectionStrategy.Eager,
  imports: [MatIcon, MatIconButton]
})
export class HelpPanelComponent implements OnInit, OnDestroy {
  gadgetTitle: string = '';
  hasData: boolean = false;
  loading: boolean = false;
  renderedHtml: string = '';
  private destroy$ = new Subject<void>();
  // Guards against a slow-loading fetch for a previous gadget's help topic
  // resolving after the user has already switched to another gadget.
  private requestId = 0;
  private anchor = '';
  private readonly element = inject(ElementRef<HTMLElement>);

  constructor(
    private eventService: EventService,
    private changeDetectorRef: ChangeDetectorRef,
    private helpContent: HelpContentService
  ) {}

  ngOnInit(): void {
    this.eventService.listenForOpenHelpPanelEvent()
      .pipe(takeUntil(this.destroy$))
      .subscribe((event) => {
        const data: IHelpPanelData = event.data;
        this.anchor = data.anchor ?? '';
        this.loadHelp(data.title, data.helpTopic);
      });

    this.eventService.listenForCloseHelpPanelEvent()
      .pipe(takeUntil(this.destroy$))
      .subscribe(() => {
        this.clearPanel();
      });
  }

  close(): void {
    this.eventService.emitCloseHelpPanelEvent();
  }

  private loadHelp(title: string, helpTopic: string): void {
    const thisRequestId = ++this.requestId;
    this.gadgetTitle = title;
    this.hasData = true;
    this.loading = true;
    this.renderedHtml = '';
    this.changeDetectorRef.detectChanges();

    this.helpContent.html(helpTopic)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (html) => {
          if (thisRequestId !== this.requestId) return;
          this.renderedHtml = html;
          this.loading = false;
          this.changeDetectorRef.detectChanges();
          // A cited section: once its page is drawn, its heading is brought into view.
          const body = this.element.nativeElement.querySelector('.help-body');
          if (body && this.anchor) findHeading(body, this.anchor)?.scrollIntoView({ block: 'start' });
        },
        error: () => {
          if (thisRequestId !== this.requestId) return;
          this.renderedHtml = '';
          this.loading = false;
          this.changeDetectorRef.detectChanges();
        }
      });
  }

  private clearPanel(): void {
    this.requestId++;
    this.gadgetTitle = '';
    this.hasData = false;
    this.loading = false;
    this.renderedHtml = '';
    this.changeDetectorRef.detectChanges();
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }
}
