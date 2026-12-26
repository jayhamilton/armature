import { BehaviorSubject } from 'rxjs';
import type { IBoard } from './board.model';

/**
 * The board the person is looking at, as it is on screen right now. The board draws it and the layout
 * panel lists its rows from it, so the two cannot disagree (INC-11a). Null until the first read.
 */
const subject = new BehaviorSubject<IBoard | null>(null);

export const boardOnScreen = {
  board$: subject.asObservable(),
  current: () => subject.value,
  show: (board: IBoard | null) => subject.next(board),
  /** Changes a copy of the board and shows it. `mutate` runs once, now, so it may also save the copy. */
  change(mutate: (board: IBoard) => void): void {
    if (!subject.value) return;
    const next = structuredClone(subject.value);
    mutate(next);
    subject.next(next);
  },
};
