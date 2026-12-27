import { useLayoutEffect, useRef } from 'react';
import { stillGadget } from '@armature/elements';
import { gadgetElement } from './gadget-drag';

/**
 * What follows the pointer while a gadget is dragged: a still picture of its card. A second live gadget would
 * read its data again, and an MCP App would run twice.
 */
export function GadgetGhost({ instanceId }: { instanceId: number }) {
  const ref = useRef<HTMLDivElement>(null);
  useLayoutEffect(() => {
    const card = gadgetElement(instanceId)?.querySelector('.MuiCard-root');
    if (!card || !ref.current) return;
    const copy = card.cloneNode(true) as Element;
    stillGadget(card, copy);
    ref.current.replaceChildren(copy);
  }, [instanceId]);
  return <div ref={ref} className="gadget-ghost" data-testid="gadget-ghost" />;
}
