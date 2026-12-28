import { Suspense, useEffect, useLayoutEffect, useRef, useState } from 'react';
import { animationService } from '../../animation/animation.service';
import { eventService } from '../../eventservice/event.service';
import { boardService } from '../../board/board.service';
import { mergePropertyValues } from '../common/gadget-common/gadget-base/gadget.helpers';
import type { IGadget } from '../common/gadget-common/gadget-base/gadget.model';
import { GADGET_REGISTRY } from '../gadget-registry';

/**
 * Ported from armature-ui's GadgetGridCellHostComponent. The Angular
 * version dynamically imported and `ViewContainerRef.createComponent()`d a
 * gadget class; React.lazy + Suspense (see gadget-registry.ts) already
 * gives the same code-split-per-gadget-type behavior declaratively, so this
 * host's remaining job is just: own the "live" gadget instance (so a
 * property-page save re-renders the gadget with fresh derived data without
 * a full board reload) and wire the remove/propertyChange callbacks every
 * gadget component expects.
 */
export function GadgetHost({ gadgetData }: { gadgetData: IGadget }) {
  const [liveGadget, setLiveGadget] = useState(gadgetData);
  const containerRef = useRef<HTMLDivElement>(null);

  // A different gadget instance was swapped into this host slot (e.g. board
  // reload) — reset local state rather than merging into the old one. The
  // same when the gadget's data source changed on the server (INC-04e), so
  // the gadget follows its new data link. And the same when its settings did:
  // changed in another browser, by the assistant, or by an undo. Before the
  // browser paints, so that what is new can be pointed out (INC-16d).
  const settings = JSON.stringify([gadgetData.title, gadgetData.subtitle, gadgetData.propertyPages]);
  useLayoutEffect(() => {
    setLiveGadget(gadgetData);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gadgetData.instanceId, gadgetData.dataLink?.href, gadgetData.dataLink?.sourceId, settings]);

  useEffect(() => {
    animationService.gadgetEnter(containerRef.current);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [liveGadget.instanceId]);

  const GadgetComponent = GADGET_REGISTRY[liveGadget.componentType];
  if (!GadgetComponent) return null;

  const handleRemove = () => {
    eventService.emitGadgetDeleteEvent({ data: liveGadget.instanceId });
  };

  const handlePropertyChange = (propertiesJSON: string) => {
    const updated = mergePropertyValues(liveGadget, JSON.parse(propertiesJSON));
    setLiveGadget(updated);
    void boardService.savePropertyPageConfigurationToDestination(propertiesJSON, liveGadget.instanceId).then((saved) => {
      // The endpoint may have been picked, changed, or taken away: the gadget follows the source it was saved with.
      if (saved) setLiveGadget((live) => ({ ...live, dataSource: saved.dataSource, dataLink: saved.dataLink }));
    });
  };

  return (
    <div ref={containerRef} data-flip-id={liveGadget.instanceId}>
      <Suspense fallback={null}>
        <GadgetComponent
          gadget={liveGadget}
          onRemove={handleRemove}
          onPropertyChange={handlePropertyChange}
        />
      </Suspense>
    </div>
  );
}
