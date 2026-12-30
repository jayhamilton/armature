import { ChangeDetectorRef, SimpleChange } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { EventService } from '../eventservice/event.service';
import { DynamicFormComponent } from './dynamic-form.component';
import { PropertyControlService } from './property-control.service';

/**
 * When another gadget takes the configuration panel, a change still waiting out the debounce is handed to the
 * panel, which saves it to the gadget it was made for (ConfigPanelComponent).
 */
describe('DynamicFormComponent pending change', () => {
  let form: DynamicFormComponent;

  beforeEach(() => {
    const changeDetector = { detectChanges: () => undefined, markForCheck: () => undefined } as unknown as ChangeDetectorRef;
    form = new DynamicFormComponent(new PropertyControlService(), TestBed.inject(EventService), changeDetector);
    form.propertyPages = [
      { displayName: 'Configuration', groupId: 'config', position: 10, properties: [{ key: 'title', label: 'Title', value: 'Bar Chart', controlType: 'textbox', required: true, order: 1 }] },
    ] as never;
    form.instanceId = 1;
    form.ngOnChanges({ instanceId: new SimpleChange(undefined, 1, true) });
  });

  afterEach(() => form.ngOnDestroy());

  it('has nothing waiting before anything is changed', () => {
    expect(form.takePendingChange()).toBeNull();
  });

  it('hands over a change once, before it has been sent', () => {
    form.form.get('title')!.setValue('Line A');
    form.form.markAsDirty();

    expect(JSON.parse(form.takePendingChange()!)).toEqual({ title: 'Line A' });
    expect(form.takePendingChange()).toBeNull();
  });

  it('has nothing waiting once the change has been saved', () => {
    form.form.get('title')!.setValue('Line A');
    form.form.markAsDirty();
    form.saveForm();

    expect(form.takePendingChange()).toBeNull();
  });
});
