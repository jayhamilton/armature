import { ApplicationRef, Injectable, inject } from '@angular/core';
import { gsap } from 'gsap';
import { Flip } from 'gsap/Flip';
import { SplitText } from 'gsap/SplitText';

gsap.registerPlugin(Flip, SplitText);

/**
 * Central home for GSAP motion so timings and easing stay consistent, and so
 * the reduced-motion check lives in exactly one place rather than at each
 * call site.
 *
 * Durations are deliberately short — this is a dashboard people keep open all
 * day, so motion should read as polish and never as something to wait for.
 */
@Injectable({
  providedIn: 'root',
})
export class AnimationService {
  private readonly ENTER_DURATION = 0.32;
  private readonly LEAVE_DURATION = 0.22;
  private readonly STAGGER = 0.05;

  /**
   * Gadgets are created independently by their own host components, so there
   * is no single place that knows "this is the 3rd of 5". Any enters landing
   * within this window are treated as one batch and stepped, which turns a
   * board load into a stagger while a single add still animates immediately.
   */
  private readonly STAGGER_WINDOW_MS = 60;

  private readonly LAYOUT_DURATION = 0.42;

  /** Attribute Flip uses to match a gadget across a full re-render. */
  static readonly FLIP_ID_ATTR = 'data-flip-id';

  private staggerIndex = 0;
  private lastEnterAt = 0;
  private landed = { id: '', until: 0 };

  private layoutState: Flip.FlipState | null = null;
  private flip: gsap.core.Timeline | null = null;
  /** Counts layout changes, so one still waiting for its gadgets gives way to the next. */
  private flipRun = 0;
  private readonly appRef = inject(ApplicationRef);
  /** The board's height before the change. */
  private boardHeight = 0;
  private suppressEnter = false;
  private suppressTimer: any = null;

  get prefersReducedMotion(): boolean {
    return window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false;
  }

  /**
   * The gadget with this id was just dropped: the ghost has already brought it into view, so its next enter,
   * in the column it lands in, is not animated.
   */
  skipNextEnter(instanceId: number): void {
    this.landed = { id: String(instanceId), until: Date.now() + 1000 };
  }

  /** Fades and lifts a gadget into place. No-op under reduced motion. */
  gadgetEnter(element: HTMLElement): void {
    // During a layout flip a gadget that changes column is rebuilt, so it
    // would fire its enter animation and fight the flip that is already
    // moving it from its old position.
    if (this.suppressEnter) return;
    if (this.prefersReducedMotion || !element) return;
    if (element.getAttribute(AnimationService.FLIP_ID_ATTR) === this.landed.id && Date.now() < this.landed.until) return;

    const now = Date.now();
    this.staggerIndex =
      now - this.lastEnterAt < this.STAGGER_WINDOW_MS ? this.staggerIndex + 1 : 0;
    this.lastEnterAt = now;

    gsap.from(element, {
      opacity: 0,
      y: 12,
      duration: this.ENTER_DURATION,
      delay: this.staggerIndex * this.STAGGER,
      ease: 'power2.out',
      // Leaving a transform behind would fight cdkDrag, which positions
      // dragged cards with transforms of its own.
      clearProps: 'opacity,transform',
    });
  }

  private get board(): HTMLElement | null {
    return document.querySelector('.board-grid');
  }

  /**
   * Keeps the board and its rows as tall as they are now. Out of the flow, the gadgets would leave them with no height:
   * lower rows would move up under gadgets on their way there, and what is around the board would cut them off.
   */
  private holdBoard(): void {
    const { board } = this;
    if (!board) return;
    const rows = [...board.querySelectorAll<HTMLElement>('.board-row')].map((row) => ({ row, height: row.offsetHeight }));
    board.style.minHeight = `${Math.max(this.boardHeight, board.offsetHeight)}px`;
    for (const { row, height } of rows) row.style.minHeight = `${height}px`;
  }

  private releaseBoard(): void {
    for (const held of [this.board, ...(this.board?.querySelectorAll<HTMLElement>('.board-row') ?? [])]) {
      if (held) held.style.minHeight = '';
    }
  }

  /**
   * Records where every gadget currently sits, ahead of a change that will
   * move them — a row's column count changing, a row being added, removed,
   * or reordered.
   *
   * A gadget that stays in its column keeps its element; one that lands in
   * another column is built again there, so Flip matches elements to the
   * recorded positions via the FLIP_ID_ATTR the gadget factory stamps on
   * each one. Without that they would be treated as unrelated elements.
   *
   * `{ kill: false }` matters here specifically because a person previewing
   * layouts clicks through several before settling — by default Flip.getState
   * force-completes (snaps) any Flip tween still running on these elements
   * before capturing a new state, so a second change mid-animation would cut
   * the first one short. This opts out of that snap and instead captures
   * wherever the elements currently, visually are — mid-flight or at rest —
   * so the next flip continues smoothly instead of restarting from a jump.
   *
   * Once recorded, the running motion is stopped and its inline styles are
   * removed: a kept element would otherwise stay absolute, or invisible, with
   * nothing left to finish it (INC-11g).
   */
  beginLayoutFlip(): void {
    if (this.prefersReducedMotion) return;

    // `kill` is a real, documented Flip.getState option that GSAP's bundled
    // Flip.d.ts just doesn't declare — the cast is working around a gap in
    // their types, not weakening ours.
    this.layoutState = Flip.getState(
      `[${AnimationService.FLIP_ID_ATTR}]`,
      { kill: false } as Flip.FlipStateVars
    );
    this.boardHeight = this.board?.offsetHeight ?? 0;
    this.flipRun++;
    this.flip?.kill();
    this.releaseBoard();
    this.flip = null;
    if (this.layoutState.targets.length > 0) {
      gsap.killTweensOf(this.layoutState.targets);
      gsap.set(this.layoutState.targets, { clearProps: 'all' });
    }
    this.setSuppressEnter(true);
  }

  /**
   * Animates gadgets from their recorded positions to wherever the re-render
   * put them. Must be called after the DOM has actually updated. `gadgets` is
   * how many the board has now, when that may have changed, and `changed` are
   * the ones to point out.
   *
   * Two things have to be true for this to actually animate anything, and
   * neither is true by default:
   *
   * 1. `Flip.from(state, vars)` only re-matches elements by FLIP_ID_ATTR
   *    against a fresh `vars.targets` selector. Leave `targets` unset and it
   *    falls back to `state.targets` — the *original* elements captured in
   *    beginLayoutFlip — some of which Angular has by now replaced, so the
   *    tween would run against detached, unrendered nodes and produce no
   *    visible motion.
   * 2. Gadgets are loaded via a dynamic `import()` (see
   *    GadgetGridCellHostComponent), which is asynchronous even for an
   *    already-cached chunk. detectChanges() only rebuilds the column
   *    structure synchronously; the new gadget elements — and the
   *    FLIP_ID_ATTR they stamp on themselves once loaded — don't exist yet
   *    by the time this runs. Re-querying the DOM immediately would just
   *    match zero elements.
   */
  completeLayoutFlip(gadgets?: number, changed: readonly number[] = []): void {
    const state = this.layoutState;
    this.layoutState = null;
    const run = this.flipRun;

    if (!state) {
      this.setSuppressEnter(false);
      if (changed.length > 0) {
        void this.waitForGadgetElements(gadgets ?? 0).then(() => run === this.flipRun && this.pointOut(changed));
      }
      return;
    }

    this.waitForGadgetElements(gadgets ?? state.targets.length).then(() => {
      if (run !== this.flipRun) return;
      // A gadget built again is in the page now, but without its height until it is drawn.
      this.appRef.tick();
      this.holdBoard();
      this.flip = Flip.from(state, {
        // Forces GSAP to re-query the live DOM and match by FLIP_ID_ATTR
        // instead of reusing the stale (by now destroyed) captured elements.
        targets: `[${AnimationService.FLIP_ID_ATTR}]`,
        duration: this.LAYOUT_DURATION,
        ease: 'power2.inOut',
        // Takes the gadgets out of flow while they move, so a card travelling
        // between columns of different widths doesn't drag the layout with it.
        absolute: true,
        nested: true,
        // Gadgets with no recorded position are genuinely new (or gone) rather
        // than moving, so they get a plain fade instead of a flight path.
        onEnter: (elements) =>
          gsap.fromTo(
            elements,
            { opacity: 0, scale: 0.96 },
            { opacity: 1, scale: 1, duration: this.ENTER_DURATION, ease: 'power2.out' }
          ),
        onLeave: (elements) =>
          gsap.to(elements, {
            opacity: 0,
            scale: 0.96,
            duration: this.LEAVE_DURATION,
            ease: 'power2.in',
          }),
        onComplete: () => {
          this.releaseBoard();
          this.setSuppressEnter(false);
        },
      });
      this.pointOut(changed);
    });
  }

  /**
   * Every current layout mutation (row add/remove/move, column layout
   * change, width change) preserves the total gadget count — it only
   * relocates them — so the count recorded at beginLayoutFlip is exactly
   * what should exist again once every dynamic import above has resolved.
   * Resolves early if they're already there; otherwise waits for the
   * FLIP_ID_ATTR mutations that mark each gadget as mounted, capped by a
   * timeout so a failed gadget load can't hang the suppression indefinitely
   * (the existing setSuppressEnter fallback timer still releases it either
   * way).
   */
  private waitForGadgetElements(expectedCount: number): Promise<void> {
    const selector = `[${AnimationService.FLIP_ID_ATTR}]`;

    if (document.querySelectorAll(selector).length >= expectedCount) {
      return Promise.resolve();
    }

    return new Promise<void>((resolve) => {
      const finish = () => {
        clearTimeout(timeoutId);
        observer.disconnect();
        resolve();
      };

      const observer = new MutationObserver(() => {
        if (document.querySelectorAll(selector).length >= expectedCount) {
          finish();
        }
      });

      observer.observe(document.body, {
        attributes: true,
        attributeFilter: [AnimationService.FLIP_ID_ATTR],
        subtree: true,
      });

      const timeoutId = setTimeout(finish, 2000);
    });
  }

  /**
   * Flip's onComplete does not fire when there was nothing to animate, so the
   * suppression is also released on a timer — otherwise one no-op layout
   * change would silently disable every later enter animation.
   */
  private setSuppressEnter(value: boolean): void {
    this.suppressEnter = value;

    if (this.suppressTimer) {
      clearTimeout(this.suppressTimer);
      this.suppressTimer = null;
    }

    if (value) {
      this.suppressTimer = setTimeout(() => {
        this.suppressEnter = false;
        this.suppressTimer = null;
        this.releaseBoard();
      }, (this.LAYOUT_DURATION + 0.5) * 1000);
    }
  }

  /**
   * Shows what the assistant, or someone else, just changed (INC-16d): each gadget's edge lights up in its color, and new
   * words in a note come line by line. The first one is brought into view.
   */
  private pointOut(instanceIds: readonly number[]): void {
    if (instanceIds.length === 0) return;
    // A gadget built again has its words only once it is drawn.
    this.appRef.tick();
    const cards = instanceIds.flatMap((id) => document.querySelector<HTMLElement>(`[data-flip-id="${id}"] .gadget-card`) ?? []);
    cards[0]?.scrollIntoView({ block: 'nearest', behavior: this.prefersReducedMotion ? 'auto' : 'smooth' });
    for (const card of cards) {
      const edge = document.createElement('div');
      edge.className = 'gadget-edge';
      card.append(edge);
      gsap
        .timeline({ onComplete: () => edge.remove() })
        .fromTo(edge, { opacity: 0 }, { opacity: 1, duration: 0.25 })
        .to(edge, { opacity: 0, duration: 0.8 }, '+=1.6');
      const words = card.querySelector('.gadget-text');
      if (!words || this.prefersReducedMotion) continue;
      const split = SplitText.create([...words.children], { type: 'lines', aria: 'none' });
      gsap.from(split.lines, { opacity: 0, duration: 0.4, stagger: 0.09, onComplete: () => split.revert() });
    }
  }

  /** A card opens full size, or goes back: it grows from where it was and shrinks back to it. */
  moveCard(card: HTMLElement, change: () => void): void {
    if (this.prefersReducedMotion) return change();
    const from = Flip.getState(card);
    change();
    Flip.from(from, { duration: this.LAYOUT_DURATION, ease: 'power2.inOut', zIndex: 5 });
  }

  /**
   * Fades a gadget out. Resolves when the element is safe to remove, or
   * immediately under reduced motion so removal is never delayed.
   */
  gadgetLeave(element: HTMLElement): Promise<void> {
    if (this.prefersReducedMotion || !element) return Promise.resolve();

    return new Promise<void>((resolve) => {
      gsap.to(element, {
        opacity: 0,
        y: -8,
        scale: 0.98,
        duration: this.LEAVE_DURATION,
        ease: 'power2.in',
        onComplete: () => resolve(),
      });
    });
  }
}
