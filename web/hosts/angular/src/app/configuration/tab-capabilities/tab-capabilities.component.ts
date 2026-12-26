import { ChangeDetectionStrategy, ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormField, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatTooltip } from '@angular/material/tooltip';
import {
  canConfigure,
  canUnregister,
  contributionSummary,
  lifecycleSteps,
  ProblemError,
  settingsChanges,
  type CapabilityConfiguration,
  type CapabilityResource,
  type LifecycleRelation,
  type Problem,
} from '@armature/core';
import { SyncController } from 'src/app/board/sync-controller.service';
import { ConfirmDialogComponent } from 'src/app/shared/confirm-dialog/confirm-dialog.component';
import { ErrorPresenterComponent, type ErrorPresenterData } from 'src/app/shared/error-presenter/error-presenter.component';
import { DynamicFormComponent } from 'src/app/dynamic-form/dynamic-form.component';
import { IPropertyPage } from 'src/app/gadgets/common/gadget-common/gadget-base/gadget.model';

/** A refusal as a problem, so the error presenter can draw it; anything else as a plain one. */
function problemOf(error: unknown, title: string): Problem {
  return error instanceof ProblemError ? error.problem : { type: 'about:blank', title, status: 0, detail: String(error) };
}

/**
 * The Capabilities tab (INC-06e), the same as the React host's: every registered capability with its state
 * and what it adds, a button for each lifecycle step its links offer, its settings in the dynamic form, and a
 * form to register a manifest. Nothing here knows a capability by name; what may be done comes from the links.
 */
@Component({
  selector: 'app-tab-capabilities',
  templateUrl: './tab-capabilities.component.html',
  styleUrls: ['./tab-capabilities.component.scss'],
  changeDetection: ChangeDetectionStrategy.Eager,
  imports: [FormsModule, MatButton, MatTooltip, MatFormField, MatLabel, MatInput, DynamicFormComponent],
})
export class TabCapabilitiesComponent implements OnInit {
  capabilities: CapabilityResource[] | undefined;
  manifest = '';
  message = '';
  /** Whether the list offered arm:register (SPEC-INC-10, 10c); the Register form shows only then. */
  canRegister = false;
  settings: { capability: CapabilityResource; configuration: CapabilityConfiguration; pages: IPropertyPage[] } | undefined;
  readonly steps = lifecycleSteps;
  readonly summary = contributionSummary;
  readonly configurable = canConfigure;
  readonly removable = canUnregister;

  constructor(
    private syncController: SyncController,
    private dialog: MatDialog,
    private changeDetectorRef: ChangeDetectorRef
  ) {}

  get signedIn(): boolean {
    return this.syncController.sync.signedIn;
  }

  private get client() {
    return this.syncController.sync.capabilities();
  }

  ngOnInit(): void {
    if (this.signedIn) void this.load();
  }

  async load(): Promise<void> {
    try {
      const catalog = await this.client.catalog();
      this.capabilities = catalog.capabilities;
      this.canRegister = catalog.canRegister;
    } catch (error) {
      this.capabilities = [];
      this.show(problemOf(error, 'The capabilities could not be read'), 'Capabilities');
    }
    this.changeDetectorRef.markForCheck();
  }

  async follow(capability: CapabilityResource, relation: LifecycleRelation): Promise<void> {
    try {
      const changed = await this.client.follow(capability, relation);
      this.capabilities = (this.capabilities ?? []).map((each) => (each.id === changed.id ? changed : each));
      this.message = `${changed.displayName} is ${changed.state.toLowerCase()}.`;
    } catch (error) {
      this.show(problemOf(error, 'That did not work'), capability.displayName);
    }
    this.changeDetectorRef.markForCheck();
  }

  async register(): Promise<void> {
    let parsed: unknown;
    try {
      parsed = JSON.parse(this.manifest);
    } catch {
      this.show({ type: 'about:blank', title: 'The manifest is not JSON', status: 0, detail: 'Paste the whole manifest.json.' }, 'Register a capability');
      return;
    }
    try {
      const created = await this.client.register(parsed);
      this.capabilities = [...(this.capabilities ?? []).filter((each) => each.id !== created.id), created];
      this.manifest = '';
      this.message = `${created.displayName} is registered.`;
    } catch (error) {
      this.show(problemOf(error, 'The manifest was not registered'), 'Register a capability');
    }
    this.changeDetectorRef.markForCheck();
  }

  async openSettings(capability: CapabilityResource): Promise<void> {
    try {
      const configuration = await this.client.configuration(capability);
      // The pages are made once per opening: the form rebuilds whenever they change.
      const pages: IPropertyPage[] = [
        { displayName: configuration.title, groupId: 'settings', position: 0, properties: configuration.properties as unknown as IPropertyPage['properties'] },
      ];
      this.settings = { capability, configuration, pages };
    } catch (error) {
      this.show(problemOf(error, 'The settings could not be read'), capability.displayName);
    }
    this.changeDetectorRef.markForCheck();
  }

  async saveSettings(valuesJson: string): Promise<void> {
    const settings = this.settings;
    if (!settings) return;
    const changes = settingsChanges(settings.configuration, JSON.parse(valuesJson) as Record<string, unknown>);
    if (Object.keys(changes).length === 0) return;
    try {
      settings.configuration = await this.client.configure(settings.capability, changes);
    } catch (error) {
      this.show(problemOf(error, 'The settings were not saved'), settings.capability.displayName);
    }
  }

  remove(capability: CapabilityResource): void {
    const ref = this.dialog.open(ConfirmDialogComponent, {
      width: '380px',
      data: { title: 'Remove capability', message: `Remove "${capability.displayName}" and everything it adds?`, confirmLabel: 'Remove' },
    });
    ref.afterClosed().subscribe(async (confirmed) => {
      if (!confirmed) return;
      try {
        await this.client.unregister(capability);
        this.capabilities = (this.capabilities ?? []).filter((each) => each.id !== capability.id);
        if (this.settings?.capability.id === capability.id) this.settings = undefined;
        this.message = `${capability.displayName} is removed.`;
      } catch (error) {
        this.show(problemOf(error, 'The capability was not removed'), capability.displayName);
      }
      this.changeDetectorRef.markForCheck();
    });
  }

  private show(problem: Problem, subject: string): void {
    const data: ErrorPresenterData = { problem, subject, remedies: [], handledLinks: [] };
    this.dialog.open(ErrorPresenterComponent, { data, width: '560px' });
  }
}
