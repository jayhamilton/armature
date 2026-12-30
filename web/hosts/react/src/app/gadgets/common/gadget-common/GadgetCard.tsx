import type { CSSProperties, ReactNode } from 'react';
import type { CommandLink } from '@armature/core';
import { gadgetLook } from '@armature/elements';
import Card from '@mui/material/Card';
import CardContent from '@mui/material/CardContent';
import { configOf } from './gadget-base/gadget.helpers';
import { GadgetHeader } from './gadget-header/GadgetHeader';
import type { GadgetComponentProps } from './gadget-base/gadget-component.types';

/**
 * The card every gadget has: its header and its body, in the gadget's color (web/hosts/gadget-card.css). Dragging it is
 * BoardColumn's, through @dnd-kit.
 */
export function GadgetCard({
  gadget,
  onRemove,
  onPropertyChange,
  inConfig,
  onToggleConfigMode,
  helpTopic,
  commands,
  growing = false,
  children,
}: GadgetComponentProps & {
  inConfig: boolean;
  onToggleConfigMode: () => void;
  helpTopic: string;
  /** The commands the gadget offers now, from its data's links (INC-06d). */
  commands?: readonly CommandLink[];
  /** As tall as what is in it, for a note or an MCP App; the others have a height by type. */
  growing?: boolean;
  children: ReactNode;
}) {
  const look = gadgetLook(gadget.componentType, configOf(gadget));
  return (
    <Card
      className={['gadget-card', look.tinted && 'gadget-card--tinted', look.transparent && 'gadget-card--transparent'].filter(Boolean).join(' ')}
      style={{ '--app-subject': look.subject } as CSSProperties}
    >
      <GadgetHeader
        title={gadget.title}
        subtitle={gadget.subtitle}
        iconpath={gadget.icon}
        inConfig={inConfig}
        onToggleConfigMode={onToggleConfigMode}
        gadgetInstanceId={gadget.instanceId}
        gadgetPropertyPages={gadget.propertyPages}
        gadgetType={gadget.componentType}
        propertyChangeCallback={onPropertyChange}
        helpTopic={helpTopic}
        commands={commands}
        onRemove={onRemove}
      />
      <CardContent className="gadget-body" style={growing ? undefined : { height: look.height }}>
        {children}
      </CardContent>
    </Card>
  );
}
