import { sentenceTitle } from '@armature/core';
import { Component, OnInit, OnDestroy, ChangeDetectionStrategy, ChangeDetectorRef, ViewChild } from '@angular/core';
import { Subject } from 'rxjs';
import { takeUntil } from 'rxjs/operators';
import { EventService } from '../eventservice/event.service';
import { IPropertyPage } from '../gadgets/common/gadget-common/gadget-base/gadget.model';
import { DynamicFormComponent } from '../dynamic-form/dynamic-form.component';
import { MatIcon } from '@angular/material/icon';
import { MatIconButton } from '@angular/material/button';

export interface IConfigPanelData {
  title: string;
  instanceId: number;
  propertyPages: IPropertyPage[];
  gadgetType: string;
  propertyChangeCallback: (propertiesJSON: string) => void;
}

@Component({
  selector: 'app-config-panel',
  templateUrl: './config-panel.component.html',
  styleUrls: ['./config-panel.component.scss'],
  changeDetection: ChangeDetectionStrategy.Eager,
  imports: [DynamicFormComponent, MatIcon, MatIconButton]
})
export class ConfigPanelComponent implements OnInit, OnDestroy {
  gadgetTitle: string = '';
  /** "Bar chart settings" rather than "Configure: Bar Chart" (SPEC-INC-21, 21b). */
  readonly sentenceTitle = sentenceTitle;
  instanceId: number = -1;
  propertyPages: IPropertyPage[] = [];
  gadgetType = '';
  hasData: boolean = false;
  private propertyChangeCallback: ((propertiesJSON: string) => void) | null = null;
  @ViewChild(DynamicFormComponent) private form?: DynamicFormComponent;
  private destroy$ = new Subject<void>();

  constructor(
    private eventService: EventService,
    private changeDetectorRef: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.eventService.listenForOpenConfigPanelEvent()
      .pipe(takeUntil(this.destroy$))
      .subscribe((event) => {
        const data: IConfigPanelData = event.data;
        // Another gadget takes the panel (one is configured at a time): a change to this one still waiting to be
        // sent goes to this one, before the form is rebuilt for the next.
        if (this.hasData && data.instanceId !== this.instanceId) {
          const pending = this.form?.takePendingChange();
          if (pending) this.propertyChangeCallback?.(pending);
        }
        this.gadgetTitle = data.title;
        this.instanceId = data.instanceId;
        this.propertyPages = data.propertyPages;
        this.gadgetType = data.gadgetType;
        this.propertyChangeCallback = data.propertyChangeCallback;
        this.hasData = true;
        this.changeDetectorRef.detectChanges();
      });

    this.eventService.listenForCloseConfigPanelEvent()
      .pipe(takeUntil(this.destroy$))
      .subscribe(() => {
        this.clearPanel();
      });
  }

  onPropertyChange(propertiesJSON: string): void {
    if (this.propertyChangeCallback) {
      this.propertyChangeCallback(propertiesJSON);
    }
  }

  close(): void {
    this.eventService.emitCloseConfigPanelEvent();
    this.eventService.emitBoardGadgetPropertyChangeEvent();
  }

  private clearPanel(): void {
    this.gadgetTitle = '';
    this.instanceId = -1;
    this.propertyPages = [];
    this.gadgetType = '';
    this.hasData = false;
    this.propertyChangeCallback = null;
    this.changeDetectorRef.detectChanges();
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }
}
