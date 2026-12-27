import { createElement, useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { appLinkOf, commandsOf, followGadgetData, type CommandLink, type FollowedGadgetData, type GadgetDataState } from '@armature/core';
import { defineGadgetElement } from '@armature/elements';
import { syncController } from '../../board/sync-controller';
import { GadgetCard } from '../common/gadget-common/GadgetCard';
import { useGadgetConfigMode } from '../common/gadget-common/gadget-base/useGadgetConfigMode';
import { GadgetDataNotice } from './GadgetDataNotice';
import type { GadgetComponentProps } from '../common/gadget-common/gadget-base/gadget-component.types';
import type { IGadget } from '../common/gadget-common/gadget-base/gadget.model';

/** Shorter cards for gadgets that show one value. */
const CONTENT_HEIGHT: Record<string, number> = { StatisticComponent: 160 };

/**
 * The gadget's help page: a contributed type's own topic on the server (INC-06d), else
 * `BarChartComponent` -> `bar-chart`, the built in page.
 */
function helpTopicOf(gadget: IGadget): string {
  if (gadget.helpTopic) return gadget.helpTopic;
  return gadget.componentType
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

export interface GadgetDataRead {
  readonly state: GadgetDataState;
  readonly value: unknown;
  readonly commands: readonly CommandLink[];
  /** `arm:app` when the gadget is drawn by a capability's MCP App (INC-07d). */
  readonly app?: string;
  /** Reads the data source again now. */
  readonly retry: () => void;
}

/**
 * Its data source's value and the commands it offers with it, followed by core (INC-04e, INC-06d, INC-14a),
 * which also says when the value is not there or is no longer current.
 */
export function useGadgetData(gadget: IGadget): GadgetDataRead {
  const href = gadget.dataLink?.href;
  const boardId = gadget.dataLink?.boardId;
  const endpointId = gadget.dataLink?.endpointId;
  const [state, setState] = useState<GadgetDataState>({ status: href ? 'loading' : 'none' });
  const followed = useRef<FollowedGadgetData | undefined>(undefined);
  useEffect(() => {
    const link = href && boardId ? { href, boardId, ...(endpointId ? { endpointId } : {}) } : undefined;
    const following = followGadgetData(syncController, link, setState);
    followed.current = following;
    return () => following.stop();
  }, [href, boardId, endpointId]);
  const retry = useCallback(() => followed.current?.retry(), []);
  const { resource } = state;
  return { state, value: resource?.value, commands: commandsOf(resource), app: appLinkOf(resource), retry };
}

/**
 * A built in gadget drawn by its custom element from `@armature/elements` (INC-04e): the card is this
 * host's, the body is the element every host shares.
 */
export function ElementGadget({ gadget, onRemove, onPropertyChange }: GadgetComponentProps) {
  const [inConfig, toggleConfigMode] = useGadgetConfigMode(gadget);
  const [tag, setTag] = useState<string | undefined>(undefined);
  const config = useMemo(() => configOf(gadget), [gadget]);
  const { state, value: data, commands, retry } = useGadgetData(gadget);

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
      helpTopic={helpTopicOf(gadget)}
      commands={commands}
      contentHeight={CONTENT_HEIGHT[gadget.componentType]}
    >
      <GadgetDataNotice state={state} onRetry={retry}>
        {tag ? createElement(tag, { config, data, 'data-testid': 'gadget-element' }) : null}
      </GadgetDataNotice>
    </GadgetCard>
  );
}
