import { LitElement, css, html, type CSSResultGroup } from "lit";
import { misfit, type DataShape } from "./fit.js";
import type { GadgetConfig } from "./values.js";

/**
 * The base of every built in gadget element (ADR-0015). Inputs are properties, never attributes:
 * `config` (the gadget's property values by key) and `data` (its data source's value, when it has one).
 * The element is the gadget's body; the card around it (title, configure, remove) is the host's
 * (SPEC-INC-04, decision 9).
 *
 * Theming: the elements read the hosts' `--app-*` custom properties, which reach inside shadow roots.
 */
export class GadgetElement extends LitElement {
  static override properties = {
    config: { attribute: false },
    data: { attribute: false },
  };

  static override styles: CSSResultGroup = css`
    :host {
      display: block;
      box-sizing: border-box;
      width: 100%;
      height: 100%;
      min-height: 0;
      color: inherit;
      font: inherit;
    }
    .empty {
      display: flex;
      align-items: center;
      justify-content: center;
      height: 100%;
      color: var(--app-text-secondary, #62686b);
      font-size: 14px;
      text-align: center;
    }
  `;

  /** The gadget's property values by key. */
  declare config: GadgetConfig;

  /** The data source's value; `undefined` when the gadget has none or it has not arrived yet. */
  declare data: unknown;

  constructor() {
    super();
    this.config = {};
    this.data = undefined;
  }

  /** What the gadget draws from a data source; `undefined` for one that takes none, such as a video. */
  protected readonly shape: DataShape | undefined = undefined;

  /** A value that is new since it was last drawn lights up for a moment in the gadget's color (INC-16c). */
  protected lightUp(value: Element | null | undefined): void {
    if (!value || matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    value.animate([{ color: "var(--app-subject, #1a73e8)", opacity: 0.2 }, { color: "var(--app-subject, #1a73e8)", opacity: 1, offset: 0.35 }, {}], {
      duration: 1400,
      easing: "ease-out",
    });
  }

  /** Shown instead of the gadget when its data source's answer cannot be drawn. */
  protected misfit() {
    const reason = this.shape && misfit(this.shape, this.data);
    return reason ? html`<div class="empty" part="misfit">${reason}</div>` : undefined;
  }
}

/** Defines the element once, so loading a module twice (or two hosts on one page) is harmless. */
export function define(tag: string, element: CustomElementConstructor): void {
  if (!customElements.get(tag)) customElements.define(tag, element);
}
