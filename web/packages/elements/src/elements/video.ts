import { css, html, type CSSResultGroup } from "lit";
import { GadgetElement, define } from "../gadget-element.js";
import { bool, text, youtubeEmbed } from "../values.js";

/** `armature-video`: a YouTube video from `videoUrl`, embedded from youtube-nocookie.com by its id alone. */
export class VideoElement extends GadgetElement {
  static override styles: CSSResultGroup = [
    GadgetElement.styles,
    css`
      iframe {
        width: 100%;
        height: 100%;
        border: 0;
        border-radius: 4px;
      }
    `,
  ];

  override render() {
    const embed = youtubeEmbed(text(this.config, "videoUrl"), bool(this.config, "autoplay"));
    return embed
      ? html`<iframe
          src=${embed}
          title=${text(this.config, "title", "Video")}
          allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
          allowfullscreen
        ></iframe>`
      : html`<div class="empty">Enter a YouTube URL or video ID in the gadget configuration.</div>`;
  }
}

define("armature-video", VideoElement);
