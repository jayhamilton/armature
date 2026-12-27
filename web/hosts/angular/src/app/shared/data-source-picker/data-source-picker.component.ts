import { ChangeDetectorRef, Component, forwardRef, Input, OnInit, ChangeDetectionStrategy } from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';
import { MatIcon } from '@angular/material/icon';
import { MatMenu, MatMenuTrigger, MatMenuItem } from '@angular/material/menu';
import { MatTooltip } from '@angular/material/tooltip';
import { pickableSources, type PickableSources } from '@armature/core';
import { showsShape } from '@armature/elements';
import { SyncController } from '../../board/sync-controller.service';

/**
 * Stored as a gadget instance's dataSource property value. Not a dataset's id: the gadget shows the values typed in
 * its own form.
 */
const MANUAL = 'manual';

/**
 * Which dataset (if any) a gadget shows, among those its type can draw, plus the permanent Manual option (INC-14b).
 * The library calls the control `endpoint-picker`, which saved gadgets keep.
 */
@Component({
    selector: 'app-data-source-picker',
    templateUrl: './data-source-picker.component.html',
    styleUrls: ['./data-source-picker.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    providers: [
        {
            provide: NG_VALUE_ACCESSOR,
            useExisting: forwardRef(() => DataSourcePickerComponent),
            multi: true,
        },
    ],
    imports: [MatIcon, MatMenu, MatMenuTrigger, MatMenuItem, MatTooltip]
})
export class DataSourcePickerComponent implements ControlValueAccessor, OnInit {
  @Input() gadgetType = '';

  readonly manual = MANUAL;

  value: string = MANUAL;
  disabled = false;
  sources: PickableSources | null = null;

  private newest = 0;
  private onChange: (value: string) => void = () => {};
  private onTouched: () => void = () => {};

  constructor(private syncController: SyncController, private changeDetector: ChangeDetectorRef) {}

  ngOnInit(): void {
    this.load();
  }

  private load(): void {
    const mine = ++this.newest;
    const show = (sources: PickableSources) => {
      if (mine !== this.newest) return;
      this.sources = sources;
      this.changeDetector.markForCheck();
    };
    const picked = this.value === MANUAL ? undefined : this.value;
    pickableSources(this.syncController.sync, picked, (shape) => showsShape(this.gadgetType, shape)).then(
      show,
      // No backend, or no session: only Manual, rather than breaking the gadget's whole form.
      () => show({ choices: [], pickedName: undefined })
    );
  }

  get label(): string {
    if (this.value === MANUAL) return 'Manual';
    const picked = this.sources?.choices.find(({ id }) => id === this.value)?.name ?? this.sources?.pickedName;
    return picked ?? (this.sources ? 'Not found' : '…');
  }

  select(value: string): void {
    this.value = value;
    this.onChange(this.value);
    this.onTouched();
  }

  menuClosed(): void {
    this.onTouched();
  }

  writeValue(value: string): void {
    this.value = value || MANUAL;
    // Forms write the first value before ngOnInit, and later ones when another gadget is configured.
    if (this.sources) this.load();
  }

  registerOnChange(fn: (value: string) => void): void {
    this.onChange = fn;
  }

  registerOnTouched(fn: () => void): void {
    this.onTouched = fn;
  }

  setDisabledState(isDisabled: boolean): void {
    this.disabled = isDisabled;
  }
}
