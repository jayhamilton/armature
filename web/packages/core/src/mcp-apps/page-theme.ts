import type { AppBridge } from "@modelcontextprotocol/ext-apps/app-bridge";

/** Light or dark, as the page is where the view's frame stands: the host's `color-scheme` there. */
export function themeAt(frame: HTMLElement): "light" | "dark" {
  return getComputedStyle(frame).colorScheme.includes("dark") ? "dark" : "light";
}

/** Tells the view each time the page changes between light and dark; returns how to stop. */
export function followTheme(frame: HTMLElement, bridge: () => AppBridge | undefined): () => void {
  let known = themeAt(frame);
  const observer = new MutationObserver(() => {
    const theme = themeAt(frame);
    if (theme === known) return;
    known = theme;
    bridge()?.setHostContext({ theme });
  });
  observer.observe(document.body, { attributes: true, attributeFilter: ["class"] });
  return () => observer.disconnect();
}
