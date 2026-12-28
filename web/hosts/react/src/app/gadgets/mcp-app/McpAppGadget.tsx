import { useEffect, useRef, useState } from 'react';
import { McpAppGadgetClient, mountMcpAppGadget, type MountedMcpAppGadget, type McpAppResource } from '@armature/core';
import { syncController } from '../../board/sync-controller';
import { GadgetCard } from '../common/gadget-common/GadgetCard';
import { useGadgetConfigMode } from '../common/gadget-common/gadget-base/useGadgetConfigMode';
import type { GadgetComponentProps } from '../common/gadget-common/gadget-base/gadget-component.types';
import { useGadgetData } from '../element/ElementGadget';

/**
 * A gadget drawn by a capability's own MCP App (INC-07d, ADR-0030): the card is this host's, the body is the
 * service's view in a sandboxed iframe. The view and its trust level come from the gadget data's `arm:app`;
 * its data is the gadget's data, sent again whenever the data changes; every message it sends is checked
 * against its trust level in core, and its tool calls go to the server, which checks them again.
 */
export function McpAppGadget({ gadget, onRemove, onPropertyChange }: GadgetComponentProps) {
  const [inConfig, toggleConfigMode] = useGadgetConfigMode(gadget);
  const { value, commands, app: appHref } = useGadgetData(gadget);
  const frameRef = useRef<HTMLIFrameElement>(null);
  const mounted = useRef<MountedMcpAppGadget | undefined>(undefined);
  const latest = useRef<unknown>(value);
  const [app, setApp] = useState<McpAppResource | undefined>(undefined);
  const [ready, setReady] = useState(false);
  const [message, setMessage] = useState<string>();

  latest.current = value;

  useEffect(() => {
    if (!appHref) return;
    let live = true;
    new McpAppGadgetClient(syncController.session())
      .read(appHref)
      .then(
        (read) => live && setApp(read),
        (error: unknown) => live && setMessage(error instanceof Error ? error.message : String(error)),
      );
    return () => {
      live = false;
    };
  }, [appHref]);

  useEffect(() => {
    const frame = frameRef.current;
    if (!app || !frame) return;
    setReady(false);
    const client = new McpAppGadgetClient(syncController.session());
    const mount = mountMcpAppGadget(frame, app, latest.current, {
      callTool: (name, args) => client.callTool(app, name, args),
      onReady: () => setReady(true),
      onRefused: (refused) => setMessage(`The app asked for something it may not do: ${refused.reason}.`),
      onError: (error) => setMessage(error.message),
    });
    mounted.current = mount;
    return () => {
      mount.unmount();
      mounted.current = undefined;
    };
  }, [app]);

  useEffect(() => {
    mounted.current?.update(value);
  }, [value]);

  return (
    <GadgetCard
      gadget={gadget}
      onRemove={onRemove}
      onPropertyChange={onPropertyChange}
      inConfig={inConfig}
      onToggleConfigMode={toggleConfigMode}
      helpTopic={gadget.helpTopic ?? 'mcp-app'}
      commands={commands}
      growing
    >
      <div className="mcp-app-gadget" data-testid="mcp-app-gadget" data-trust={app?.trust} data-ready={ready ? 'true' : 'false'}>
        {message && (
          <p className="mcp-app-gadget__message" data-testid="mcp-app-message">
            {message}
          </p>
        )}
        <iframe
          ref={frameRef}
          className="mcp-app-gadget__frame"
          sandbox="allow-scripts"
          title={gadget.title}
          data-testid="mcp-app-frame"
          style={{ width: '100%', minHeight: 160, border: 0 }}
        />
      </div>
    </GadgetCard>
  );
}
