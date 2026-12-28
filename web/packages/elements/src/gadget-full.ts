/** Runs a change that moves or resizes the card, animated the host's way. */
export type Move = (card: HTMLElement, change: () => void) => void;

const closers = new WeakMap<HTMLElement, () => void>();

/** Whether the card is open full size. */
export function isFull(card: HTMLElement): boolean {
  return closers.has(card);
}

/**
 * Opens a gadget's card full size, or puts it back (INC-16c). The card stays where it is in the page and is shown above
 * everything as a popover: moved elsewhere, a chart would start again and an app's frame would load again. Escape, a
 * click beside it, and moving the focus out of it put it back.
 *
 * @param changed told whether it is open, each time that changes
 */
export function toggleFull(card: HTMLElement, move: Move, changed: (open: boolean) => void): void {
  const opened = closers.get(card);
  if (opened) return opened();

  const slot = card.parentElement!;
  const before = document.activeElement as HTMLElement | null;
  const listening = new AbortController();
  const close = (): void => {
    if (!closers.delete(card)) return;
    listening.abort();
    move(card, () => {
      card.hidePopover();
      for (const name of ["popover", "role", "aria-modal", "aria-label"]) card.removeAttribute(name);
      slot.style.minHeight = "";
    });
    changed(false);
    if (card.contains(before)) before?.focus({ preventScroll: true });
  };
  closers.set(card, close);

  move(card, () => {
    slot.style.minHeight = `${slot.offsetHeight}px`;
    card.popover = "manual";
    card.setAttribute("role", "dialog");
    card.setAttribute("aria-modal", "true");
    card.setAttribute("aria-label", card.querySelector(".gadget-title")?.textContent ?? "");
    card.showPopover();
  });
  changed(true);

  const { signal } = listening;
  document.addEventListener("keydown", (event) => {
    if (event.key !== "Escape") return;
    event.preventDefault();
    event.stopPropagation();
    close();
  }, { signal, capture: true });
  document.addEventListener("pointerdown", (event) => {
    // The backdrop is the card's own, so a click on it comes to the card, outside its box.
    const box = card.getBoundingClientRect();
    if (event.clientX < box.left || event.clientX > box.right || event.clientY < box.top || event.clientY > box.bottom) close();
  }, { signal, capture: true });
  document.addEventListener("focusin", (event) => {
    if (!card.contains(event.target as Node)) close();
  }, { signal });
  // Nothing to drop it on while it is open.
  for (const name of ["pointerdown", "mousedown", "touchstart"]) {
    card.addEventListener(name, (event) => event.stopPropagation(), { signal, capture: true, passive: true });
  }
}
