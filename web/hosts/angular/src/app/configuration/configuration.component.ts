import { Component, ChangeDetectionStrategy, inject } from '@angular/core';
import { MatDialogTitle, MatDialogContent, MatDialogActions, MatDialogRef } from '@angular/material/dialog';
import { CdkScrollable } from '@angular/cdk/scrolling';
import { MatTabGroup, MatTab, MatTabContent } from '@angular/material/tabs';
import { TabBoardsComponent } from './tab-boards/tab-boards.component';
import { TabApplicationComponent } from './tab-application/tab-application.component';
import { TabEndpointsComponent } from './tab-endpoints/tab-endpoints.component';
import { TabDatasetsComponent } from './tab-datasets/tab-datasets.component';
import { TabCapabilitiesComponent } from './tab-capabilities/tab-capabilities.component';
import { MatButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import { settingsTabHelp, type HelpTopic } from '@armature/core';
import { SettingsHelpComponent } from './settings-help.component';

@Component({
    selector: 'app-configuration',
    templateUrl: './configuration.component.html',
    styleUrls: ['./configuration.component.scss'],
    changeDetection: ChangeDetectionStrategy.Eager,
    imports: [MatDialogTitle, CdkScrollable, MatDialogContent, MatTabGroup, MatTab, MatTabContent, TabBoardsComponent, TabApplicationComponent, TabEndpointsComponent, TabDatasetsComponent, TabCapabilitiesComponent, MatDialogActions, MatButton, MatIcon, SettingsHelpComponent]
})
export class ConfigurationComponent {

  /** The tabs' labels, in order: the help link names the open one, and its help page is named after it. */
  readonly tabs = ['Application', 'Boards', 'Endpoints', 'Datasets', 'Capabilities'];
  tabIndex = 0;

  /**
   * Whether the help side panel is open. Each tab has a help link at the end of the tab names, named for the open tab;
   * it opens the panel inside the dialog, beside the tab, on that tab's page. The dialog keeps its size and the tab
   * makes room. While the panel is open it follows the tab, the same as the React host.
   */
  helpOpen = false;

  /** The open tab's help, kept as one object until the tab changes. */
  help: HelpTopic = settingsTabHelp(this.tabs[0]);

  selectTab(index: number) {
    this.tabIndex = index;
    this.help = settingsTabHelp(this.tabs[index]);
  }

  toggleHelp() {
    this.helpOpen = !this.helpOpen;
  }

  // Optional so the component still renders outside a dialog (its spec
  // creates it directly).
  private readonly dialogRef = inject(MatDialogRef<ConfigurationComponent>, { optional: true });

  closeDialog() {
    this.helpOpen = false;
    this.dialogRef?.close();
  }

}

