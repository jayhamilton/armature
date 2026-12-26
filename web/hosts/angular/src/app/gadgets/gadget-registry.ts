import { Type } from '@angular/core';
import { GADGET_ELEMENTS } from '@armature/elements';
import { GadgetBase } from './common/gadget-common/gadget-base/gadget.base';

// Each entry is a dynamic import rather than a static one, so the bundler
// code-splits every gadget into its own chunk — a gadget type is only
// downloaded the first time a board actually needs to render one, instead of
// every gadget shipping in the app's initial bundle regardless of use.
export type GadgetLoader = () => Promise<Type<GadgetBase>>;

const elementGadget: GadgetLoader = () =>
  import('./element/element-gadget.component').then((m) => m.ElementGadgetComponent);

// componentType (from library.json / an IGadget) -> loader. Every built in gadget with a custom
// element in @armature/elements is drawn by it (INC-04e); the text gadget keeps its own component
// until the elements have a markdown sanitizer the dependency policy allows.
export const GADGET_REGISTRY: Record<string, GadgetLoader> = {
  ...Object.fromEntries(Object.keys(GADGET_ELEMENTS).map((componentType) => [componentType, elementGadget])),
  TextComponent: () =>
    import('./text/text.component').then((m) => m.TextComponent),
  // A capability's own MCP App (INC-07d): the service's view, sandboxed and held to its trust level.
  McpAppGadget: () =>
    import('./mcp-app/mcp-app-gadget.component').then((m) => m.McpAppGadgetComponent),
};
