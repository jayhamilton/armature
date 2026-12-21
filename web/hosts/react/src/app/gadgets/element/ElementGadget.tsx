import { createElement, useEffect, useMemo, useState } from 'react';
import { defineGadgetElement } from '@armature/elements';
import { syncController } from '../../board/sync-controller';
import { GadgetCard } from '../common/gadget-common/GadgetCard';
import { useGadgetConfigMode } from '../common/gadget-common/gadget-base/useGadgetConfigMode';
import type { GadgetComponentProps } from '../common/gadget-common/gadget-base/gadget-component.types';
import type { IGadget } from '../common/gadget-common/gadget-base/gadget.model';

/** Shorter cards for gadgets that show one value. */
const CONTENT_HEIGHT: Record<string, number> = { StatisticComponent: 160 };

/** `BarChartComponent` -> `bar-chart`, the gadget's help page. */
function helpTopicOf(componentType: string): string {
  return componentType
    .replace(/Component$/, '')
    .replace(/([a-z])([A-Z])/g, '$1-$2')
    .toLowerCase();
}

/** The gadget's property values by key, as the elements take them (ADR-0015). */
function configOf(gadget: IGadget): Record<string, unknown> {
  const config: Record<string, unknown> = { title: gadget.title };
  for (const page of gadget.propertyPages ?? []) {
    for (const property of page.properties ?? []) {
      config[property.key] = property.value;
    }
  }
  return config;
}

/**
 * Its data source's value, read through `arm:data` with the session, and read again when the board's
 * event stream says it changed (INC-04e). `undefined` without a data source or a session.
 */
function useGadgetData(gadget: IGadget): unknown {
  const href = gadget.dataLink?.href;
  const boardId = gadget.dataLink?.boardId;
  const [read, setRead] = useState<{ href: string; value: unknown } | undefined>(undefined);
  useEffect(() => {
    if (!href || !boardId || !syncController.signedIn) return;
    let live = true;
    const fetchData = () =>
      syncController
        .gadgetData()
        .read(href)
        .then((resource) => {
          if (live) setRead({ href, value: resource?.value });
        })
        .catch(() => undefined);
    void fetchData();
    const stop = syncController.boardEvents().follow(boardId, (event) => {
      if (event.type === 'reset' || (event.type === 'gadget-data-changed' && event.dataHref === href)) void fetchData();
    });
    return () => {
      live = false;
      stop();
    };
  }, [href, boardId]);
  return read && read.href === href ? read.value : undefined;
}

/**
 * A built in gadget drawn by its custom element from `@armature/elements` (INC-04e): the card is this
 * host's, the body is the element every host shares.
 */
export function ElementGadget({ gadget, onRemove, onPropertyChange }: GadgetComponentProps) {
  const [inConfig, toggleConfigMode] = useGadgetConfigMode(gadget);
  const [tag, setTag] = useState<string | undefined>(undefined);
  const config = useMemo(() => configOf(gadget), [gadget]);
  const data = useGadgetData(gadget);

  useEffect(() => {
    let live = true;
    void defineGadgetElement(gadget.componentType).then((defined) => live && setTag(defined));
    return () => {
      live = false;
    };
  }, [gadget.componentType]);

  return (
    <GadgetCard
      gadget={gadget}
      onRemove={onRemove}
      onPropertyChange={onPropertyChange}
      inConfig={inConfig}
      onToggleConfigMode={toggleConfigMode}
      helpTopic={helpTopicOf(gadget.componentType)}
      contentHeight={CONTENT_HEIGHT[gadget.componentType]}
    >
      {tag ? createElement(tag, { config, data, 'data-testid': 'gadget-element' }) : null}
    </GadgetCard>
  );
}
