import { ChangeDetectionStrategy, Component, ElementRef, EventEmitter, Input, OnChanges, OnDestroy, OnInit, Output } from '@angular/core';
import { defineApprovedHosts } from '@armature/elements';
import { SyncController } from 'src/app/board/sync-controller.service';

/** The hosts an organization's endpoints may be on (INC-14c), in the element every host shares. */
@Component({
  selector: 'app-approved-hosts',
  template: '',
  styles: ':host { display: block; }',
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class ApprovedHostsComponent implements OnInit, OnChanges, OnDestroy {
  /** The address being typed. */
  @Input() address = '';
  @Output() changed = new EventEmitter<void>();

  private element: HTMLElement | undefined;
  private destroyed = false;

  constructor(private place: ElementRef<HTMLElement>, private syncController: SyncController) {}

  ngOnInit(): void {
    void defineApprovedHosts().then((tag) => {
      if (this.destroyed) return;
      this.element = Object.assign(document.createElement(tag), {
        client: this.syncController.sync.endpoints(),
        address: this.address ?? '',
      });
      this.element.addEventListener('armature-hosts-change', () => this.changed.emit());
      this.place.nativeElement.replaceChildren(this.element);
    });
  }

  ngOnChanges(): void {
    if (this.element) Object.assign(this.element, { address: this.address ?? '' });
  }

  ngOnDestroy(): void {
    this.destroyed = true;
  }
}
