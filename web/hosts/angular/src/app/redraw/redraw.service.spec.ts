import { ApplicationRef, ChangeDetectionStrategy, Component, provideZonelessChangeDetection } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { EventService } from '../eventservice/event.service';
import { RedrawService } from './redraw.service';

/** A screen that keeps plain fields and sets them from a subscription, as this host's screens do. */
@Component({
  selector: 'redraw-probe',
  template: `{{ text }}`,
  changeDetection: ChangeDetectionStrategy.Eager,
})
class ProbeComponent {
  text = 'before';
}

describe('RedrawService', () => {
  let host: HTMLElement;
  let probe: ProbeComponent;

  beforeEach(async () => {
    TestBed.configureTestingModule({ providers: [provideZonelessChangeDetection()] });
    host = document.createElement('redraw-probe');
    document.body.append(host);
    const app = TestBed.inject(ApplicationRef);
    probe = app.bootstrap(ProbeComponent, host).instance;
    // Every redraw the start asked for is done: nothing but the test asks for the next one.
    await app.whenStable();
    expect(host.textContent).toBe('before');
  });

  afterEach(() => host.remove());

  it('draws a plain field that changed outside any event Angular sees', async () => {
    probe.text = 'after';
    TestBed.inject(RedrawService).redraw();
    await TestBed.inject(ApplicationRef).whenStable();
    expect(host.textContent).toBe('after');
  });

  it('follows every event of the event service', async () => {
    const events = TestBed.inject(EventService);
    events.listenForBoardAddRowEvent().subscribe(() => (probe.text = 'row added'));
    events.emitBoardAddRowEvent();
    await TestBed.inject(ApplicationRef).whenStable();
    expect(host.textContent).toBe('row added');
  });
});
