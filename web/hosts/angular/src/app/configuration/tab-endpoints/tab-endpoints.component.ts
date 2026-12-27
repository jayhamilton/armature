import { DataSource } from '@angular/cdk/table';
import { Component, ChangeDetectionStrategy, ChangeDetectorRef, inject } from '@angular/core';
import { UntypedFormBuilder, UntypedFormControl, UntypedFormGroup, ReactiveFormsModule } from '@angular/forms';
import { Observable, ReplaySubject } from 'rxjs';
import { MatDialog } from '@angular/material/dialog';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatFormField, MatLabel, MatHint } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatSelect, MatOption } from '@angular/material/select';
import { MatButton, MatIconButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import { MatTable, MatColumnDef, MatHeaderCellDef, MatHeaderCell, MatCellDef, MatCell, MatHeaderRowDef, MatHeaderRow, MatRowDef, MatRow } from '@angular/material/table';
import { MatTooltip } from '@angular/material/tooltip';
import { ConfirmDialogComponent } from 'src/app/shared/confirm-dialog/confirm-dialog.component';
import type { EndpointResource, EndpointWrite } from '@armature/core';
import { describeAnswer } from '@armature/elements';
import { SyncController } from 'src/app/board/sync-controller.service';
import { ApprovedHostsComponent } from './approved-hosts.component';
import { ENDPOINT_AUTH_TYPES } from './endpoint.model';

/** What *Test* found out about the endpoint in the form. */
type TestOutcome = { running: true; message?: undefined; answer?: undefined } | { running: false; message: string; answer?: string };

const reasonOf = (error: unknown) => (error instanceof Error ? error.message : String(error));


/**
 * The endpoints gadgets can read. Someone whose list offers `arm:create` may define, change, and test them;
 * everyone else sees which there are (INC-14a).
 */
@Component({
    selector: 'app-tab-endpoints',
    templateUrl: './tab-endpoints.component.html',
    styleUrls: ['./tab-endpoints.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [
        ApprovedHostsComponent, ReactiveFormsModule,
        MatFormField, MatLabel, MatHint, MatInput, MatSelect, MatOption, MatButton, MatIcon,
        MatTable, MatColumnDef, MatHeaderCellDef, MatHeaderCell, MatCellDef, MatCell,
        MatIconButton, MatTooltip, MatHeaderRowDef, MatHeaderRow, MatRowDef, MatRow,
    ]
})
export class TabEndpointsComponent {
  readonly authTypes = ENDPOINT_AUTH_TYPES;

  form: UntypedFormGroup;
  name = new UntypedFormControl('');
  address = new UntypedFormControl('');
  description = new UntypedFormControl('');
  authType = new UntypedFormControl('none');
  authHeaderName = new UntypedFormControl('');
  credentialUser = new UntypedFormControl('');
  credentialValue = new UntypedFormControl('');

  /** Kept as they are: nothing on screen uses them since gadgets pick datasets (INC-14b). */
  private tags: EndpointResource['tags'] = [];

  dataSource = new EndpointDataSource([]);
  endpoints: EndpointResource[] = [];
  canChange = false;
  loadError: string | null = null;
  test: TestOutcome | null = null;

  selectedId?: string;
  editMode = false;

  // The app is zoneless, so an HTTP response alone does not schedule change
  // detection; without this the "No endpoints defined yet." message stayed
  // hidden after deleting the last endpoint.
  private readonly changeDetector = inject(ChangeDetectorRef);

  constructor(
    private syncController: SyncController,
    private dialog: MatDialog,
    private snackBar: MatSnackBar,
    fb: UntypedFormBuilder
  ) {
    this.form = fb.group({
      name: this.name,
      address: this.address,
      description: this.description,
      authType: this.authType,
      authHeaderName: this.authHeaderName,
      credentialUser: this.credentialUser,
      credentialValue: this.credentialValue,
    });

    // What a test said holds for the form it was run on.
    this.form.valueChanges.subscribe(() => (this.test = null));

    this.loadData();
  }

  get isBasicAuth(): boolean {
    return this.authType.value === 'basic';
  }

  get isHeaderAuth(): boolean {
    return this.authType.value === 'header';
  }

  get requiresCredential(): boolean {
    return this.authType.value !== 'none';
  }

  get displayedColumns(): string[] {
    return this.canChange ? ['name', 'address', 'tools'] : ['name', 'address'];
  }

  private get client() {
    return this.syncController.sync.endpoints();
  }

  loadData() {
    this.client
      .catalog()
      .then(
        ({ endpoints, canChange }) => {
          this.endpoints = endpoints;
          this.canChange = canChange;
          this.loadError = null;
          this.dataSource.setData(endpoints);
        },
        (error: unknown) => (this.loadError = reasonOf(error))
      )
      .finally(() => this.changeDetector.markForCheck());
  }

  /** Reads the endpoint as the form describes it, without saving it. */
  runTest() {
    // A test of what the form said before it changed is not shown.
    const running: TestOutcome = { running: true };
    const finish = (outcome: TestOutcome) => {
      if (this.test === running) this.test = outcome;
      this.changeDetector.markForCheck();
    };
    this.test = running;
    this.client.test(this.buildWritePayload(), this.editMode ? this.selectedId : undefined).then(
      ({ milliseconds, value, shortened }) =>
        finish({
          running: false,
          message: `Answered in ${milliseconds} ms. ${describeAnswer(value)}${shortened ? ' Long lists and texts are cut short here.' : ''}`,
          answer: JSON.stringify(value, null, 2),
        }),
      (error: unknown) => finish({ running: false, message: reasonOf(error) })
    );
  }

  create() {
    if (this.editMode) {
      this.update();
      return;
    }

    this.client.create(this.buildWritePayload()).then(
      () => this.saved(),
      (error: unknown) => this.showError('Could not save the endpoint.', error)
    );
  }

  update() {
    if (!this.selectedId) return;

    this.client.update(this.selectedId, this.buildWritePayload()).then(
      () => this.saved(),
      (error: unknown) => this.showError('Could not save the endpoint.', error)
    );
  }

  private saved(): void {
    this.editMode = false;
    this.selectedId = undefined;
    this.resetForm();
    this.loadData();
  }

  private showError(what: string, error: unknown): void {
    this.snackBar.open(`${what} ${reasonOf(error)}`, 'Dismiss', { duration: 5000 });
  }

  edit(item: EndpointResource) {
    this.name.setValue(item.name);
    this.address.setValue(item.address);
    this.description.setValue(item.description);
    this.authType.setValue(item.authType);
    this.authHeaderName.setValue(item.authHeaderName || '');
    this.credentialUser.setValue(item.credentialUser || '');
    // Never prefilled - the backend doesn't return a stored credential
    // value, so leaving this blank on edit means "keep the existing one".
    this.credentialValue.setValue('');
    this.tags = item.tags;
    this.selectedId = item.id;
    this.editMode = true;
    this.form.markAsDirty();
  }

  delete(item: EndpointResource) {
    const ref = this.dialog.open(ConfirmDialogComponent, {
      width: '380px',
      data: {
        title: 'Delete Endpoint',
        message: `Delete endpoint "${item.name}"? This cannot be undone.`,
        confirmLabel: 'Delete',
      },
    });
    ref.afterClosed().subscribe((confirmed) => {
      if (confirmed) {
        this.client.remove(item.id).then(
          () => this.loadData(),
          (error: unknown) => this.showError('Could not delete the endpoint.', error)
        );
      }
    });
  }

  resetEditMode() {
    this.editMode = false;
    this.selectedId = undefined;
    this.resetForm();
  }

  resetForm() {
    this.form.reset({ authType: 'none' });
    this.tags = [];
  }

  private buildWritePayload(): EndpointWrite {
    return {
      name: this.name.value,
      address: this.address.value,
      description: this.description.value,
      tags: this.tags,
      authType: this.authType.value,
      ...(this.isHeaderAuth ? { authHeaderName: this.authHeaderName.value } : {}),
      ...(this.isBasicAuth ? { credentialUser: this.credentialUser.value } : {}),
      ...(this.requiresCredential && this.credentialValue.value ? { credentialValue: this.credentialValue.value } : {}),
    };
  }
}

class EndpointDataSource extends DataSource<EndpointResource> {
  private _dataStream = new ReplaySubject<EndpointResource[]>();

  constructor(initialData: EndpointResource[]) {
    super();
    this.setData(initialData);
  }

  connect(): Observable<EndpointResource[]> {
    return this._dataStream;
  }

  disconnect() {}

  setData(data: EndpointResource[]) {
    this._dataStream.next(data);
  }
}
