import { createContext, useContext, type KeyboardEvent } from 'react';

/** Moving gadgets with the keyboard (INC-12b): the board does it, and each gadget's header has the button. */
export interface GadgetMove {
  /** The gadget being moved with the keyboard. */
  readonly movingId: number | undefined;
  /** The id of the text that explains the keys. */
  readonly instructionsId: string;
  /** Picks the gadget up, or drops the one picked up. */
  toggle(instanceId: number, title: string): void;
  onKeyDown(event: KeyboardEvent): void;
  cancel(): void;
}

export const GadgetMoveContext = createContext<GadgetMove | null>(null);

export const useGadgetMove = () => useContext(GadgetMoveContext);
