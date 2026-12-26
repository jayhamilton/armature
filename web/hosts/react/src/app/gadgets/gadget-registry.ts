import { lazy } from 'react';
import { GADGET_ELEMENTS } from '@armature/elements';
import type { GadgetComponent } from './common/gadget-common/gadget-base/gadget-component.types';

const ElementGadget = lazy(() => import('./element/ElementGadget').then((m) => ({ default: m.ElementGadget })));

// Every built in gadget with a custom element in @armature/elements is drawn by it (INC-04e); each
// element is still loaded only when a board first shows one. The text gadget keeps its own component
// until the elements have a markdown sanitizer the dependency policy allows.
export const GADGET_REGISTRY: Record<string, React.LazyExoticComponent<GadgetComponent>> = {
  ...Object.fromEntries(Object.keys(GADGET_ELEMENTS).map((componentType) => [componentType, ElementGadget])),
  TextComponent: lazy(() => import('./text/Text').then((m) => ({ default: m.Text }))),
  // A capability's own MCP App (INC-07d): the service's view, sandboxed and held to its trust level.
  McpAppGadget: lazy(() => import('./mcp-app/McpAppGadget').then((m) => ({ default: m.McpAppGadget }))),
};
