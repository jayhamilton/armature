import { ChangeDetectionStrategy, Component, ElementRef, OnDestroy, OnInit } from '@angular/core';
import { defineDatasetEditor } from '@armature/elements';
import { SyncController } from 'src/app/board/sync-controller.service';

/** An organization's datasets (INC-14b), in the element every host shares. */
@Component({
  selector: 'app-tab-datasets',
  template: '',
  styles: ':host { display: block; }',
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class TabDatasetsComponent implements OnInit, OnDestroy {
  private destroyed = false;

  constructor(private place: ElementRef<HTMLElement>, private syncController: SyncController) {}

  ngOnInit(): void {
    void defineDatasetEditor().then((tag) => {
      if (this.destroyed) return;
      const editor = Object.assign(document.createElement(tag), {
        datasets: this.syncController.sync.datasets(),
        endpoints: this.syncController.sync.endpoints(),
      });
      this.place.nativeElement.replaceChildren(editor);
    });
  }

  ngOnDestroy(): void {
    this.destroyed = true;
  }
}
