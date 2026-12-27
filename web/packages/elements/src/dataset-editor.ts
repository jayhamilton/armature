import { LitElement, css, html, nothing, type TemplateResult } from "lit";
import { define } from "./gadget-element.js";
import { choiceOf, choose, describeReading, fieldsOf, firstChoice, kindsFor, listsIn, readingOf, toggle, valuesIn, type AnswerField, type DatasetChoice, type DatasetKind, type DatasetReading } from "./dataset-form.js";
import { gadgetsForShape } from "./fit.js";
import { defineGadgetElement } from "./index.js";

interface Definition extends DatasetReading {
  readonly name: string;
  readonly description: string;
  readonly endpoint: { readonly id: string };
  readonly path: string;
  readonly pollSeconds: number;
}

interface Dataset extends Definition {
  readonly id: string;
  readonly _links?: Readonly<Record<string, unknown>>;
}

interface Preview {
  readonly answer: unknown;
  readonly value: unknown;
  readonly shortened: boolean;
}

/** What the editor needs of `@armature/core`'s `DatasetClient`. */
export interface DatasetEditorClient {
  catalog(): Promise<{ datasets: Dataset[]; canCreate: boolean }>;
  create(definition: Definition): Promise<unknown>;
  update(id: string, definition: Definition): Promise<unknown>;
  remove(id: string): Promise<void>;
  preview(definition: Omit<Definition, "name" | "description" | "shape">): Promise<Preview>;
}

/** What the editor needs of `@armature/core`'s `EndpointClient`. */
export interface DatasetEditorEndpoints {
  catalog(): Promise<{ endpoints: { id: string; name: string; address: string }[] }>;
}

interface Form {
  /** The dataset being changed; `undefined` for a new one. */
  readonly id?: string;
  readonly name: string;
  readonly description: string;
  readonly endpointId: string;
  readonly path: string;
  readonly pollSeconds: string;
}

const NEW: Form = { name: "", description: "", endpointId: "", path: "", pollSeconds: "60" };
/** How long a person has stopped picking before the service is read again. */
const PAUSE = 400;

const reasonOf = (error: unknown) => (error instanceof Error ? error.message : String(error));

/**
 * `armature-dataset-editor`: an organization's datasets, and a form to make one by picking from what a service
 * answers. It is one element for every host, like the gadgets, because the picking is the same everywhere.
 */
export class DatasetEditorElement extends LitElement {
  static override properties = {
    datasets: { attribute: false },
    endpoints: { attribute: false },
    all: { state: true },
    services: { state: true },
    canCreate: { state: true },
    problem: { state: true },
    form: { state: true },
    answer: { state: true },
    choice: { state: true },
    preview: { state: true },
    readProblem: { state: true },
    reading: { state: true },
    gadget: { state: true },
    leaving: { state: true },
    saving: { state: true },
  };

  static override styles = css`
    :host {
      display: block;
      color: var(--app-text, inherit);
      font: inherit;
      font-size: 0.9rem;
    }
    h3 {
      margin: 16px 0 8px;
      font-size: 1rem;
    }
    form {
      display: grid;
      gap: 12px;
      padding: 16px;
      border: 1px solid var(--app-border, #e0e0e0);
      border-radius: 8px;
    }
    .line {
      display: flex;
      flex-wrap: wrap;
      gap: 12px;
      align-items: end;
    }
    label.field {
      display: grid;
      gap: 4px;
      flex: 1 1 200px;
      min-width: 0;
      font-size: 0.8rem;
      color: var(--app-text-secondary, #666);
    }
    input:not([type="checkbox"]),
    select {
      box-sizing: border-box;
      width: 100%;
      min-height: 38px;
      padding: 6px 10px;
      border: 1px solid var(--app-input-border, #8a8a8a);
      border-radius: 4px;
      background: var(--app-surface, #fff);
      color: var(--app-text, #1a1a1a);
      font: inherit;
      font-size: 0.9rem;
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
    }
    button.main {
      background: var(--app-brand, #3f51b5);
      color: #fff;
    }
    button:disabled {
      opacity: 0.5;
      cursor: default;
    }
    :is(input, select, button):focus-visible {
      outline: 2px solid var(--app-brand, #3f51b5);
      outline-offset: 2px;
    }
    fieldset {
      margin: 0;
      padding: 0;
      border: 0;
      min-width: 0;
    }
    legend {
      padding: 0 0 4px;
      font-size: 0.8rem;
      color: var(--app-text-secondary, #666);
    }
    .fields {
      display: grid;
      gap: 4px;
      max-height: 240px;
      overflow: auto;
    }
    .fields > div {
      display: grid;
      grid-template-columns: minmax(0, 1fr) minmax(0, 180px);
      gap: 12px;
      align-items: center;
      min-height: 38px;
    }
    .fields label {
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }
    .note {
      margin: 0;
      color: var(--app-text-secondary, #666);
      font-size: 0.8rem;
    }
    .problem {
      margin: 0;
      padding: 8px 12px;
      border-radius: 4px;
      background: var(--app-error-bg, #fdecea);
      color: var(--app-error, #b3261e);
    }
    .drawn {
      height: 240px;
      padding: 8px;
      border: 1px dashed var(--app-border, #e0e0e0);
      border-radius: 4px;
    }
    .drawn.StatisticComponent {
      height: 120px;
    }
    .scroll {
      overflow-x: auto;
    }
    table {
      width: 100%;
      border-collapse: collapse;
    }
    th,
    td {
      padding: 8px;
      border-bottom: 1px solid var(--app-border, #e0e0e0);
      text-align: left;
      vertical-align: top;
    }
    td .line {
      gap: 8px;
      align-items: center;
    }
  `;

  declare datasets: DatasetEditorClient | undefined;
  declare endpoints: DatasetEditorEndpoints | undefined;
  declare private all: Dataset[] | undefined;
  declare private services: { id: string; name: string; address: string }[];
  declare private canCreate: boolean;
  /** Why the list or the last change failed. */
  declare private problem: string | undefined;
  declare private form: Form;
  /** What the service said; `undefined` until it was read. */
  declare private answer: unknown;
  declare private choice: DatasetChoice | undefined;
  declare private preview: Preview | undefined;
  declare private readProblem: string | undefined;
  declare private reading: boolean;
  /** The `componentType` the preview is drawn with. */
  declare private gadget: string;
  /** The dataset whose deletion is being confirmed. */
  declare private leaving: string | undefined;
  declare private saving: boolean;

  private newest = 0;
  private timer: ReturnType<typeof setTimeout> | undefined;
  private drawn: (HTMLElement & { config: unknown; data: unknown }) | undefined;

  constructor() {
    super();
    this.services = [];
    this.canCreate = false;
    this.form = NEW;
    this.reading = false;
    this.gadget = "";
    this.saving = false;
  }

  protected override firstUpdated(): void {
    void this.load();
  }

  override disconnectedCallback(): void {
    super.disconnectedCallback();
    this.newest++;
    clearTimeout(this.timer);
  }

  private async load(): Promise<void> {
    try {
      const [{ datasets, canCreate }, { endpoints }] = await Promise.all([this.datasets!.catalog(), this.endpoints!.catalog()]);
      this.all = datasets;
      this.canCreate = canCreate;
      this.services = endpoints;
      if (this.form.endpointId === "" && endpoints.length === 1) this.form = { ...this.form, endpointId: endpoints[0]!.id };
    } catch (error) {
      this.problem = `The datasets could not be read. ${reasonOf(error)}`;
    }
  }

  /** Reads the service, and afterwards what the choice makes of its answer. */
  private async read(): Promise<void> {
    clearTimeout(this.timer);
    const mine = ++this.newest;
    this.reading = true;
    this.readProblem = undefined;
    try {
      const taken = this.choice && this.answer !== undefined ? readingOf(this.choice) : undefined;
      let preview = await this.ask(taken);
      if (mine !== this.newest) return;
      if (!taken) {
        this.answer = preview.answer;
        this.choice = this.choice ? this.restored(this.choice, preview.answer) : firstChoice(preview.answer);
        if (kindsFor(this.answer, this.choice.list).length > 0) preview = await this.ask(readingOf(this.choice));
        if (mine !== this.newest) return;
      }
      this.preview = preview;
    } catch (error) {
      if (mine !== this.newest) return;
      this.preview = undefined;
      this.readProblem = reasonOf(error);
    }
    this.reading = false;
  }

  /** A saved choice on an answer read now: what is no longer in the answer is picked again. */
  private restored(choice: DatasetChoice, answer: unknown): DatasetChoice {
    const list = choice.list !== undefined && listsIn(answer).some(({ pointer }) => pointer === choice.list) ? choice.list : listsIn(answer)[0]?.pointer;
    // A saved table with every field stays one.
    const every = choice.kind === "rows" && choice.fields.length === 0;
    const next = choose(answer, { ...choice, list });
    return every ? { ...next, fields: [] } : next;
  }

  private ask(taken: DatasetReading | undefined): Promise<Preview> {
    const { select, columns, summarize } = taken ?? { select: "", columns: [], summarize: null };
    return this.datasets!.preview({
      endpoint: { id: this.form.endpointId },
      path: this.form.path.trim(),
      select,
      columns,
      summarize,
      pollSeconds: Number(this.form.pollSeconds) || 60,
    });
  }

  private pick(choice: DatasetChoice): void {
    this.choice = choice;
    this.newest++;
    clearTimeout(this.timer);
    this.timer = setTimeout(() => void this.read(), PAUSE);
  }

  /** Another service or path has another answer, so what was read and picked goes. */
  private from(change: Partial<Form>): void {
    this.form = { ...this.form, ...change };
    this.forget();
  }

  private forget(choice?: DatasetChoice): void {
    this.newest++;
    clearTimeout(this.timer);
    this.answer = undefined;
    this.choice = choice;
    this.preview = undefined;
    this.readProblem = undefined;
    this.reading = false;
  }

  private edit(dataset: Dataset): void {
    const { id, name, description, endpoint, path, pollSeconds } = dataset;
    this.form = { id, name, description, endpointId: endpoint.id, path, pollSeconds: String(pollSeconds) };
    this.problem = undefined;
    this.leaving = undefined;
    this.forget(choiceOf(dataset));
    void this.read();
    void this.updateComplete.then(() => this.renderRoot.querySelector<HTMLElement>("form [name=name]")?.focus());
  }

  private startOver(): void {
    this.form = { ...NEW, endpointId: this.services.length === 1 ? this.services[0]!.id : "" };
    this.forget();
  }

  private async save(event: Event): Promise<void> {
    event.preventDefault();
    if (!this.choice || !this.complete || this.saving) return;
    const { id, name, description, endpointId, path, pollSeconds } = this.form;
    const definition: Definition = {
      name: name.trim(),
      description: description.trim(),
      endpoint: { id: endpointId },
      path: path.trim(),
      pollSeconds: Number(pollSeconds),
      ...readingOf(this.choice),
    };
    this.saving = true;
    await this.change("saved", async () => {
      await (id === undefined ? this.datasets!.create(definition) : this.datasets!.update(id, definition));
      this.startOver();
    });
    this.saving = false;
  }

  private delete(dataset: Dataset): Promise<void> {
    return this.change("deleted", async () => {
      await this.datasets!.remove(dataset.id);
      this.leaving = undefined;
      if (this.form.id === dataset.id) this.startOver();
    });
  }

  private async change(what: string, run: () => Promise<void>): Promise<void> {
    this.problem = undefined;
    try {
      await run();
    } catch (error) {
      this.problem = `The dataset could not be ${what}. ${reasonOf(error)}`;
      return;
    }
    await this.load();
  }

  /** Whether what is picked can be saved. A saved dataset can be renamed while its service does not answer. */
  private get complete(): boolean {
    if (!this.choice || this.form.name.trim() === "" || this.form.endpointId === "") return false;
    if (this.answer === undefined) return this.form.id !== undefined;
    return kindsFor(this.answer, this.choice.list).some(({ kind }) => kind === this.choice?.kind);
  }

  protected override updated(): void {
    void this.draw();
  }

  /** Draws the preview with the gadget itself, so what is seen here is what a board shows. */
  private async draw(): Promise<void> {
    const place = this.renderRoot.querySelector(".drawn");
    if (!place) {
      this.drawn = undefined;
      return;
    }
    const tag = await defineGadgetElement(this.shownAs);
    if (!tag || !place.isConnected) return;
    if (this.drawn?.localName !== tag || this.drawn.parentElement !== place) {
      this.drawn = document.createElement(tag) as NonNullable<typeof this.drawn>;
      this.drawn.config = {};
      place.replaceChildren(this.drawn);
    }
    if (this.drawn.data !== this.preview?.value) this.drawn.data = this.preview?.value;
  }

  private get gadgets(): { title: string; type: string }[] {
    if (!this.choice) return [];
    const { kind } = this.choice;
    const fitting = gadgetsForShape(readingOf(this.choice).shape);
    return kind === "rows" ? fitting.filter(({ type }) => type === "TableComponent") : fitting;
  }

  private get shownAs(): string {
    return (this.gadgets.find(({ type }) => type === this.gadget) ?? this.gadgets[0])?.type ?? "";
  }

  protected override render() {
    return html`${this.problem ? html`<p class="problem" role="alert">${this.problem}</p>` : nothing}
    ${this.canCreate || this.form.id !== undefined ? this.renderForm() : nothing} ${this.renderList()}`;
  }

  private renderForm(): TemplateResult {
    const { form } = this;
    if (this.services.length === 0) {
      return html`<h3>Make a dataset</h3>
        <p class="note">A dataset reads an endpoint, and there is none yet. Someone with the Capability Admin role can define one under Endpoints.</p>`;
    }
    return html`<h3 id="making">${form.id === undefined ? "Make a dataset" : "Change a dataset"}</h3>
      <form aria-labelledby="making" @submit=${(event: Event) => void this.save(event)}>
        <div class="line">
          <label class="field"
            >Endpoint
            <select name="endpoint" .value=${form.endpointId} @change=${(event: Event) => this.from({ endpointId: valueOf(event) })}>
              <option value="" ?selected=${form.endpointId === ""}>Choose one</option>
              ${this.services.map((service) => html`<option value=${service.id} ?selected=${service.id === form.endpointId}>${service.name}</option>`)}
            </select>
          </label>
          <label class="field"
            >Path (optional)
            <input name="path" placeholder="/issues?status=open" .value=${form.path} @input=${(event: Event) => this.from({ path: valueOf(event) })} />
          </label>
          <button type="button" ?disabled=${form.endpointId === "" || this.reading} @click=${() => this.reread()}>Read</button>
        </div>
        <p class="note">
          ${this.address === "" ? nothing : html`Reads <strong>${this.address}</strong>.`} Everyone in your organization can use a dataset, so read only what
          they may all see.
        </p>
        <p class="note" role="status">${this.reading ? "Reading the endpoint…" : nothing}</p>
        ${this.readProblem ? html`<p class="problem" role="alert">${this.readProblem}</p>` : nothing} ${this.renderChoice()}
        ${this.choice ? this.renderSaving() : nothing}
      </form>`;
  }

  private get address(): string {
    const service = this.services.find(({ id }) => id === this.form.endpointId);
    return service ? service.address + this.form.path.trim() : "";
  }

  /** *Read* asks the service again, and looks for new fields in what it says. */
  private reread(): void {
    this.answer = undefined;
    void this.read();
  }

  private renderChoice(): TemplateResult | typeof nothing {
    const { answer, choice } = this;
    if (answer === undefined || !choice) return nothing;
    const lists = listsIn(answer);
    const kinds = kindsFor(answer, choice.list);
    if (kinds.length === 0) return html`<p class="problem" role="alert">The service answered, but with nothing to show. If its list is empty now, try again when it has rows.</p>`;
    const again = (change: Partial<DatasetChoice>) => this.pick(choose(answer, { ...choice, ...change }));
    return html`<div class="line">
        ${lists.length > 1
          ? select("List", choice.list ?? "", lists.map(({ pointer, label }) => [pointer, label]), (list) => again({ list, fields: [] }))
          : nothing}
        ${select("What to show", choice.kind, kinds.map(({ kind, label }) => [kind, label]), (kind) => again({ kind: kind as DatasetKind }))}
        ${this.renderPicks(answer, choice)}
      </div>
      ${choice.kind === "rows" ? this.renderFields(answer, choice) : nothing} ${this.renderPreview(choice)}`;
  }

  private renderPicks(answer: unknown, choice: DatasetChoice): TemplateResult[] {
    const fields = choice.list === undefined ? [] : fieldsOf(answer, choice.list);
    const numbers = fields.filter(({ numeric }) => numeric);
    const one = (label: string, key: "name" | "value" | "by" | "of" | "single", from: AnswerField[]) =>
      from.length === 0
        ? html`<p class="note">These rows have no numbers.</p>`
        : select(label, choice[key], from.map((field) => [field.pointer, described(field)]), (picked) => this.pick({ ...choice, [key]: picked }));
    switch (choice.kind) {
      case "values":
        return [one("Name", "name", fields), one("Number", "value", numbers)];
      case "count-by":
        return [one("Of each", "by", fields)];
      case "sum-by":
        return [one("Total of", "of", numbers), one("For each", "by", fields)];
      case "sum":
        return [one("Total of", "of", numbers)];
      case "value":
        return [one("Value", "single", valuesIn(answer))];
      default:
        return [];
    }
  }

  private renderFields(answer: unknown, choice: DatasetChoice): TemplateResult {
    const fields = fieldsOf(answer, choice.list ?? "");
    return html`<fieldset>
      <legend>Fields to show, and their column titles. Pick none to show every field.</legend>
      <div class="fields">
        ${fields.map((field) => {
          const picked = choice.fields.find(({ from }) => from === field.pointer);
          return html`<div>
            <label title=${described(field)}
              ><input type="checkbox" .checked=${picked !== undefined} @change=${() => this.pick(toggle(fields, choice, field.pointer))} /> ${described(field)}</label
            >
            ${picked
              ? html`<input aria-label=${`Title of ${field.label}`} .value=${picked.name} @change=${(event: Event) => this.rename(choice, field, event)} />`
              : nothing}
          </div>`;
        })}
      </div>
    </fieldset>`;
  }

  private rename(choice: DatasetChoice, field: AnswerField, event: Event): void {
    const typed = valueOf(event).trim();
    // Two columns cannot have one title: the second would replace the first.
    if (typed === "" || choice.fields.some(({ name, from }) => name === typed && from !== field.pointer)) {
      this.requestUpdate();
      (event.target as HTMLInputElement).value = choice.fields.find(({ from }) => from === field.pointer)?.name ?? "";
      return;
    }
    this.pick({ ...choice, fields: choice.fields.map((column) => (column.from === field.pointer ? { ...column, name: typed } : column)) });
  }

  private renderPreview(choice: DatasetChoice): TemplateResult | typeof nothing {
    if (!this.preview) return nothing;
    const adds = readingOf(choice).summarize !== null;
    return html`<div class="line">
        ${this.gadgets.length > 1
          ? select("Preview as", this.shownAs, this.gadgets.map(({ title, type }) => [type, title]), (type) => (this.gadget = type))
          : nothing}
      </div>
      <div class=${`drawn ${this.shownAs}`} role="group" aria-label="Preview"></div>
      ${adds || this.preview.shortened
        ? html`<p class="note">
            ${adds ? "This covers the rows in the service's answer. If the service sends its rows in pages, only the page this reads is counted." : nothing}
            ${this.preview.shortened ? "Only the start is shown here." : nothing}
          </p>`
        : nothing}`;
  }

  private renderSaving(): TemplateResult {
    const { form } = this;
    const set = (key: "name" | "description" | "pollSeconds") => (event: Event) => (this.form = { ...form, [key]: valueOf(event) });
    return html`<div class="line">
        <label class="field">Name <input name="name" required maxlength="100" .value=${form.name} @input=${set("name")} /></label>
        <label class="field">Description <input name="description" maxlength="300" .value=${form.description} @input=${set("description")} /></label>
        <label class="field"
          >Read again every (seconds)
          <input name="pollSeconds" type="number" required min="5" max="86400" .value=${form.pollSeconds} @input=${set("pollSeconds")} />
        </label>
      </div>
      <p class="note">The assistant uses the name and description to know what this answers.</p>
      <div class="line">
        <button class="main" type="submit" ?disabled=${!this.complete || this.saving}>${form.id === undefined ? "Save dataset" : "Save changes"}</button>
        <button type="button" @click=${() => this.startOver()}>Cancel</button>
      </div>`;
  }

  private renderList(): TemplateResult | typeof nothing {
    const { all } = this;
    if (!all) return nothing;
    if (all.length === 0) {
      return html`<h3>Datasets</h3>
        <p class="note">No datasets yet.${this.canCreate ? nothing : " You cannot make one with your roles."}</p>`;
    }
    const service = (id: string) => this.services.find((endpoint) => endpoint.id === id)?.name ?? "An endpoint that is gone";
    return html`<h3>Datasets</h3>
      <div class="scroll">
        <table>
          <thead>
            <tr><th>Name</th><th>Endpoint</th><th>Shows</th><th>Gadgets</th><th>Actions</th></tr>
          </thead>
          <tbody>
            ${all.map(
              (dataset) => html`<tr>
                <td>${dataset.name}${dataset.description ? html`<p class="note">${dataset.description}</p>` : nothing}</td>
                <td>${service(dataset.endpoint.id)}</td>
                <td>${describeReading(dataset)}</td>
                <td>${gadgetsForShape(dataset.shape).map(({ title }) => title).join(", ")}</td>
                <td>${this.renderActions(dataset)}</td>
              </tr>`,
            )}
          </tbody>
        </table>
      </div>`;
  }

  private renderActions(dataset: Dataset): TemplateResult {
    if (this.leaving === dataset.id) {
      return html`<div class="line" role="group" aria-label=${`Delete ${dataset.name}?`}>
        <span>Gadgets that show it will say that it is gone.</span>
        <button class="main" @click=${() => void this.delete(dataset)}>Delete</button>
        <button @click=${() => (this.leaving = undefined)}>Keep</button>
      </div>`;
    }
    const may = (relation: string) => dataset._links?.[relation] !== undefined;
    return html`<div class="line">
      ${may("arm:configure") ? html`<button aria-label=${`Edit ${dataset.name}`} @click=${() => this.edit(dataset)}>Edit</button>` : nothing}
      ${may("arm:remove") ? html`<button aria-label=${`Delete ${dataset.name}`} @click=${() => (this.leaving = dataset.id)}>Delete</button>` : nothing}
    </div>`;
  }
}

const valueOf = (event: Event) => (event.target as HTMLInputElement | HTMLSelectElement).value;

const described = (field: AnswerField) => (field.sample === "" ? field.label : `${field.label} (${field.sample})`);

function select(label: string, value: string, options: (readonly [value: string, label: string])[], pick: (value: string) => void): TemplateResult {
  return html`<label class="field"
    >${label}
    <select .value=${value} @change=${(event: Event) => pick(valueOf(event))}>
      ${options.map(([option, words]) => html`<option value=${option} ?selected=${option === value}>${words}</option>`)}
    </select>
  </label>`;
}

define("armature-dataset-editor", DatasetEditorElement);
