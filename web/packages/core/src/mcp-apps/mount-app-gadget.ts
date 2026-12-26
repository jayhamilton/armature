import { AppBridge, PostMessageTransport } from "@modelcontextprotocol/ext-apps/app-bridge";

import { isAllowedLink, toolResultFrom, ValidatingTransport, type McpAppResource, type McpCallToolResult, type RefusedViewMessage } from "./app-gadget.js";

export interface MountMcpAppGadgetOptions {
  /** Calls a tool for the view, through the server (`arm:app-tool`); left out when the app may call none. */
  readonly callTool?: (name: string, args: Record<string, unknown> | undefined) => Promise<McpCallToolResult>;
  /** The view finished its handshake and has its data. */
  readonly onReady?: () => void;
  /** The view sent something its trust level does not allow; it was refused. */
  readonly onRefused?: (refused: RefusedViewMessage) => void;
  readonly onError?: (error: Error) => void;
}

/** A mounted app gadget: send it new data when the gadget's data changes, and unmount it when the card goes. */
export interface MountedMcpAppGadget {
  update(data: unknown): void;
  unmount(): void;
}

/**
 * Shows a gadget's MCP App (SPEC-INC-07, 07d; ADR-0030): its HTML in the given iframe through `srcdoc`, connected
 * through the official `AppBridge` with no MCP client in the browser, so every tool call goes to Armature's server,
 * which holds it to the trust level. A {@link ValidatingTransport} refuses any message whose method the app's trust
 * level does not allow before the bridge sees it. The gadget's data is the view's tool result, sent again on each
 * {@link MountedMcpAppGadget.update}.
 *
 * The iframe must have `sandbox="allow-scripts"` and no other token: an opaque origin, no popups, no top
 * navigation. The HTML already carries the server's content security policy.
 */
export function mountMcpAppGadget(
  frame: HTMLIFrameElement,
  app: McpAppResource,
  data: unknown,
  options: MountMcpAppGadgetOptions = {},
): MountedMcpAppGadget {
  let bridge: AppBridge | undefined;
  let initialized = false;
  let latest = data;
  const fail = (err: unknown) => options.onError?.(err instanceof Error ? err : new Error(String(err)));
  const mayCallTools = app.allowedMethods.includes("tools/call") && options.callTool !== undefined;
  const mayOpenLinks = app.allowedMethods.includes("ui/open-link");

  const onLoad = () => {
    const contentWindow = frame.contentWindow;
    if (!contentWindow) return;
    const connected = new AppBridge(null, { name: "Armature", version: "1.0.0" }, {
      logging: {},
      ...(mayCallTools ? { serverTools: {} } : {}),
      ...(mayOpenLinks ? { openLinks: {} } : {}),
    });
    bridge = connected;
    connected.oninitialized = () => {
      initialized = true;
      void connected.sendToolInput({ arguments: {} });
      void connected.sendToolResult(toolResultFrom(latest) as Parameters<AppBridge["sendToolResult"]>[0]);
      options.onReady?.();
    };
    if (mayCallTools) {
      connected.oncalltool = async (params) => {
        try {
          return (await options.callTool!(params.name, params.arguments)) as Awaited<ReturnType<NonNullable<AppBridge["oncalltool"]>>>;
        } catch (error) {
          const text = error instanceof Error ? error.message : String(error);
          return { content: [{ type: "text", text }], isError: true };
        }
      };
    }
    if (mayOpenLinks) {
      connected.onopenlink = async ({ url }) => {
        if (!isAllowedLink(url, app.origins)) return { isError: true };
        window.open(url, "_blank", "noopener,noreferrer");
        return {};
      };
    }
    connected.onerror = fail;
    connected.addEventListener("sizechange", ({ height }) => {
      if (height != null) frame.style.height = `${height}px`;
    });
    const transport = new ValidatingTransport(new PostMessageTransport(contentWindow, contentWindow), app.allowedMethods, options.onRefused);
    connected.connect(transport).catch(fail);
  };

  frame.addEventListener("load", onLoad, { once: true });
  frame.srcdoc = app.html;

  return {
    update(next: unknown) {
      latest = next;
      if (bridge && initialized) {
        void bridge.sendToolResult(toolResultFrom(next) as Parameters<AppBridge["sendToolResult"]>[0]);
      }
    },
    unmount() {
      frame.removeEventListener("load", onLoad);
      void bridge?.close();
    },
  };
}
