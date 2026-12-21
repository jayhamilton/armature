import { css, html, type CSSResultGroup } from "lit";
import { GadgetElement, define } from "../gadget-element.js";
import { illustrationSrc, text } from "../values.js";

const SIZES: Record<string, number> = { small: 120, medium: 240, large: 400 };

/** `armature-illustration`: one of the built in illustrations every host serves, with a caption. */
export class IllustrationElement extends GadgetElement {
  static override styles: CSSResultGroup = [
    GadgetElement.styles,
    css`
      .content {
        display: flex;
        flex-direction: column;
        align-items: center;
        justify-content: center;
        height: 100%;
        gap: 8px;
      }
      img {
        max-width: 100%;
        max-height: 100%;
        object-fit: contain;
      }
      .caption {
        font-size: 0.9rem;
        color: var(--app-text-secondary, #666);
        text-align: center;
      }
    `,
  ];

  override render() {
    const src = illustrationSrc(text(this.config, "illustration"));
    const size = SIZES[text(this.config, "size", "medium")] ?? SIZES["medium"];
    const caption = text(this.config, "caption");
    return html`<div class="content">
      ${src
        ? html`<img src=${src} alt=${text(this.config, "altText")} style="width: ${size}px; height: ${size}px" part="image" />`
        : html`<div class="empty">Choose an illustration in the gadget configuration.</div>`}
      ${caption ? html`<div class="caption">${caption}</div>` : null}
    </div>`;
  }
}

define("armature-illustration", IllustrationElement);
