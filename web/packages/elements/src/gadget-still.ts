/**
 * Makes a copied gadget card look like the one it was copied from, for the ghost a host shows while a gadget is
 * dragged (INC-12a).
 *
 * `cloneNode` copies neither shadow roots nor what a canvas shows, and a cloned custom element or iframe starts over:
 * a chart would draw its sample data, and an MCP App would run a second time. Here each of them becomes a still
 * picture of the original. Call it as soon as the copy is made, before the browser loads the copy's iframes.
 *
 * @param original the card on the board
 * @param copy     a deep clone of it, with the same elements in the same order
 */
export function stillGadget(original: Element, copy: Element): void {
  const copies = [...copy.querySelectorAll("*")];
  [...original.querySelectorAll("*")].forEach((from, index) => {
    const to = copies[index];
    if (to) makeStill(from, to);
  });
  for (const element of [copy, ...copy.querySelectorAll("[id]")]) element.removeAttribute("id");
  copy.setAttribute("inert", "");
  copy.setAttribute("aria-hidden", "true");
}

function makeStill(from: Element, to: Element): void {
  if (from.shadowRoot) {
    const still = document.createElement("div");
    still.className = to.className;
    still.style.cssText = `width: 100%; height: 100%; ${from.getAttribute("style") ?? ""}`;
    const root = still.attachShadow({ mode: "open" });
    root.adoptedStyleSheets = [...from.shadowRoot.adoptedStyleSheets];
    for (const child of from.shadowRoot.childNodes) root.append(child.cloneNode(true));
    const inner = [...root.querySelectorAll("*")];
    [...from.shadowRoot.querySelectorAll("*")].forEach((element, index) => makeStill(element, inner[index]!));
    to.replaceWith(still);
  } else if (from instanceof HTMLCanvasElement && to instanceof HTMLCanvasElement) {
    if (from.width > 0 && from.height > 0) to.getContext("2d")?.drawImage(from, 0, 0);
  } else if (from instanceof HTMLIFrameElement) {
    const box = document.createElement("div");
    const { width, height } = from.getBoundingClientRect();
    box.style.cssText = `width: ${width}px; max-width: 100%; height: ${height}px; background: var(--app-brand-tint, rgba(0, 0, 0, 0.06));`;
    to.replaceWith(box);
  }
}
