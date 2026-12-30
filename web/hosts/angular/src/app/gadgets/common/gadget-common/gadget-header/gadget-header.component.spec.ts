import { ComponentFixture, TestBed } from '@angular/core/testing';

import { EventService } from 'src/app/eventservice/event.service';
import { GadgetHeaderComponent } from './gadget-header.component';

describe('GadgetHeaderComponent', () => {
  let component: GadgetHeaderComponent;
  let fixture: ComponentFixture<GadgetHeaderComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
    imports: [GadgetHeaderComponent]
})
    .compileComponents();
  });

  beforeEach(() => {
    fixture = TestBed.createComponent(GadgetHeaderComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  /** The panel shows one gadget at a time, so one gadget is configured at a time. */
  describe('when another gadget is configured', () => {
    let events: EventService;
    let toggles: number;
    let closes: number;

    beforeEach(() => {
      events = TestBed.inject(EventService);
      component.gadgetInstanceId = 1;
      toggles = 0;
      closes = 0;
      component.toggleConfigModeEvent.subscribe(() => {
        toggles++;
        component.inConfig = !component.inConfig;
      });
      events.listenForCloseConfigPanelEvent().subscribe(() => closes++);
    });

    function openPanelFor(instanceId: number) {
      events.emitOpenConfigPanelEvent({ data: { title: 'Other', instanceId, propertyPages: [], gadgetType: '', propertyChangeCallback: null } });
    }

    it('leaves configuration mode, and leaves the panel open for the other gadget', () => {
      component.toggleConfigMode();
      expect(component.inConfig).toBeTrue();
      expect(component.menuLabel).toBe('Exit Configuration');

      openPanelFor(2);

      expect(component.inConfig).toBeFalse();
      expect(component.menuLabel).toBe('Configure');
      expect(toggles).toBe(2);
      expect(closes).toBe(0);
    });

    it('stays in configuration mode when the panel opens for itself', () => {
      component.toggleConfigMode();
      openPanelFor(1);
      expect(component.inConfig).toBeTrue();
      expect(component.menuLabel).toBe('Exit Configuration');
      expect(toggles).toBe(1);
    });

    it('does nothing when it is not being configured', () => {
      openPanelFor(2);
      expect(component.inConfig).toBeFalse();
      expect(component.menuLabel).toBe('Configure');
      expect(toggles).toBe(0);
    });
  });
});
