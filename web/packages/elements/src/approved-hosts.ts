import { LitElement, css, html, nothing, type PropertyValues, type TemplateResult } from "lit";
import { define } from "./gadget-element.js";
import { hostOf } from "./host-of.js";

interface ApprovedHost {
  readonly host: string;
  /** Allowed by whoever runs Armature, for every organization. */
  readonly configured: boolean;
  readonly _links?: Readonly<Record<string, unknown>>;
}

/** What the element needs of `@armature/core`'s `EndpointClient`. */
export interface ApprovedHostsClient {
  hosts(): Promise<ApprovedHost[]>;
  approve(host: string): Promise<unknown>;
  withdraw(host: string): Promise<void>;
}

/** Without the pointer to the member at fault: there is only one, the host. */
const reasonOf = (error: unknown) => (error instanceof Error ? error.message : String(error)).replace(/^\/host: /, "");

/**
 * `armature-approved-hosts`: the hosts an organization's endpoints may be on (INC-14c). While someone fills in an
 * endpoint, it offers to approve the host of the address, when that needs approving. It is one element for every host
 * application, and says `armature-hosts-change` after a change.
 */
export class ApprovedHostsElement extends LitElement {
  static override properties = {
    client: { attribute: false },
    address: { attribute: false },
    all: { state: true },
    problem: { state: true },
    busy: { state: true },
  };

  static override styles = css`
    :host {
      display: block;
      margin: 8px 0;
      color: var(--app-text, inherit);
      font: inherit;
      font-size: 0.9rem;
    }
    p {
      margin: 0 0 8px;
    }
    .ask {
      display: flex;
      flex-wrap: wrap;
      gap: 8px 16px;
      align-items: center;
      margin-bottom: 8px;
      padding: 12px 16px;
      border: 1px solid var(--app-border, #e0e0e0);
      border-radius: 8px;
    }
    .ask p {
      flex: 1 1 280px;
      margin: 0;
    }
    .note {
      color: var(--app-text-secondary, #666);
      font-size: 0.8rem;
    }
    .problem {
      padding: 8px 12px;
      border-radius: 4px;
      background: var(--app-error-bg, #fdecea);
      color: var(--app-error, #b3261e);
    }
    summary {
      padding: 6px 0;
      cursor: pointer;
    }
    ul {
      margin: 0 0 8px;
      padding: 0;
      list-style: none;
    }
    li {
      display: flex;
      flex-wrap: wrap;
      gap: 4px 12px;
      align-items: center;
      min-height: 44px;
      border-bottom: 1px solid var(--app-border, #e0e0e0);
      overflow-wrap: anywhere;
    }
    li > :first-child {
      flex: 1 1 200px;
    }
    button {
      min-height: 36px;
      padding: 6px 16px;
      border: 1px solid var(--app-brand, #3f51b5);
      border-radius: 4px;
      background: transparent;
      color: var(--app-brand, #3f51b5);
      font: inherit;
      cursor: pointer;
      overflow-wrap: anywhere;
    }
    button:disabled {
      opacity: 0.5;
      cursor: default;
    }
    :is(button, summary):focus-visible {
      outline: 2px solid var(--app-brand, #3f51b5);
      outline-offset: 2px;
    }
  `;

  declare client: ApprovedHostsClient | undefined;
  /** The address being typed. */
  declare address: string;
  declare private all: ApprovedHost[] | undefined;
  declare private problem: string | undefined;
  declare private busy: boolean;

  constructor() {
    super();
    this.address = "";
    this.busy = false;
  }

  protected override firstUpdated(): void {
    void this.load();
  }

  /** What was wrong with one host says nothing about the next. */
  protected override willUpdate(changed: PropertyValues): void {
    if (this.all && changed.has("address")) this.problem = undefined;
  }

  private async load(): Promise<void> {
    try {
      this.all = await this.client!.hosts();
    } catch (error) {
      this.problem = `The approved hosts could not be read. ${reasonOf(error)}`;
    }
  }

  private async change(run: () => Promise<unknown>): Promise<void> {
    this.busy = true;
    this.problem = undefined;
    try {
      await run();
      await this.load();
      this.dispatchEvent(new CustomEvent("armature-hosts-change"));
    } catch (error) {
      this.problem = reasonOf(error);
    }
    this.busy = false;
  }

  protected override render() {
    const { all, problem } = this;
    return html`${problem ? html`<p class="problem" role="alert">${problem}</p>` : nothing} ${all ? [this.renderAsk(all), this.renderList(all)] : nothing}`;
  }

  private renderAsk(all: readonly ApprovedHost[]): TemplateResult | typeof nothing {
    const host = hostOf(this.address);
    if (host === undefined || all.some((approved) => approved.host === host)) return nothing;
    return html`<div class="ask">
      <p>Armature may not read <strong>${host}</strong> yet. Approve it if your organization trusts this service.</p>
      <button type="button" ?disabled=${this.busy} @click=${() => void this.change(() => this.client!.approve(host))}>Approve ${host}</button>
    </div>`;
  }

  private renderList(all: readonly ApprovedHost[]): TemplateResult {
    return html`<details>
      <summary>Approved hosts (${all.length})</summary>
      ${all.length === 0
        ? html`<p class="note">None yet. Enter an endpoint's address above to approve its host.</p>`
        : html`<ul>
            ${all.map(
              ({ host, configured, _links }) => html`<li>
                <span>${host}</span>
                ${configured ? html`<span class="note">Allowed for everyone by whoever runs Armature</span>` : nothing}
                ${_links?.["arm:remove"]
                  ? html`<button type="button" aria-label=${`Remove ${host}`} ?disabled=${this.busy} @click=${() => void this.change(() => this.client!.withdraw(host))}>Remove</button>`
                  : nothing}
              </li>`,
            )}
          </ul>
          <p class="note">Endpoints on a host you remove stay, but are not read until it is approved again.</p>`}
    </details>`;
  }
}

define("armature-approved-hosts", ApprovedHostsElement);
