import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { CUSTOM_ELEMENTS_SCHEMA } from '@angular/core';
import { MatDialogActions, MatDialogContent, MatDialogTitle } from '@angular/material/dialog';
import { MatButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import { MatTab, MatTabContent, MatTabGroup } from '@angular/material/tabs';
import { SettingsHelpComponent } from './settings-help.component';

import { ConfigurationComponent } from './configuration.component';

describe('ConfigurationComponent', () => {
  let component: ConfigurationComponent;
  let fixture: ComponentFixture<ConfigurationComponent>;
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ConfigurationComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()]
    })
    // The tabs' own bodies need a signed in app; these tests are about the dialog around them, so the tabs' elements
    // stay unknown elements here.
    .overrideComponent(ConfigurationComponent, {
      set: {
        imports: [MatDialogTitle, MatDialogContent, MatTabGroup, MatTab, MatTabContent, MatDialogActions, MatButton, MatIcon, SettingsHelpComponent],
        schemas: [CUSTOM_ELEMENTS_SCHEMA]
      }
    })
    .compileComponents();
  });

  beforeEach(() => {
    fixture = TestBed.createComponent(ConfigurationComponent);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  function helpLink(): HTMLButtonElement {
    return fixture.nativeElement.querySelector('.configuration-help-link');
  }

  /** Selects a tab the way a person does; the tab group reports the change a moment later. */
  async function selectTab(label: string): Promise<void> {
    const tabs = Array.from(fixture.nativeElement.querySelectorAll('[role="tab"]')) as HTMLElement[];
    tabs.find((tab) => tab.textContent?.trim() === label)!.click();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  function helpPanel(): HTMLElement | null {
    return fixture.nativeElement.querySelector('app-settings-help');
  }

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('names the open tab in its help link, and keeps the help closed until it is selected', async () => {
    expect(helpLink().textContent).toContain('Help with Application');
    expect(helpLink().getAttribute('aria-expanded')).toBe('false');
    expect(helpPanel()).toBeNull();

    await selectTab('Endpoints');
    expect(helpLink().textContent).toContain('Help with Endpoints');
  });

  it("opens the help side panel on the open tab's page, and follows the tab", async () => {
    helpLink().click();
    fixture.detectChanges();
    http.expectOne('assets/help/settings/application.md').flush('## Application tab\n\nSettings for the whole app.');
    fixture.detectChanges();

    expect(helpLink().getAttribute('aria-expanded')).toBe('true');
    expect(helpPanel()?.getAttribute('aria-label')).toBe('Help: Application tab');
    expect(helpPanel()?.textContent).toContain('Settings for the whole app.');

    await selectTab('Datasets');
    http.expectOne('assets/help/settings/datasets.md').flush('## Datasets tab\n\nA dataset is a question.');
    fixture.detectChanges();
    expect(helpPanel()?.getAttribute('aria-label')).toBe('Help: Datasets tab');
    expect(helpPanel()?.textContent).toContain('A dataset is a question.');
  });

  it('closes the help side panel from its close button', () => {
    helpLink().click();
    fixture.detectChanges();
    http.expectOne('assets/help/settings/application.md').flush('## Application tab');
    fixture.detectChanges();

    (helpPanel()!.querySelector('button[aria-label="Close help"]') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(helpPanel()).toBeNull();
    expect(helpLink().getAttribute('aria-expanded')).toBe('false');
  });

  it('says so when a tab has no help page', () => {
    helpLink().click();
    fixture.detectChanges();
    http.expectOne('assets/help/settings/application.md').flush('', { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();
    expect(helpPanel()?.textContent).toContain('No help content is available for this tab yet.');
  });
});
