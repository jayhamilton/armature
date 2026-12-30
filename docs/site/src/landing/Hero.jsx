import React, { useEffect, useRef, useState } from 'react';
import { flushSync } from 'react-dom';
import Link from '@docusaurus/Link';
import { Charges, Checks, Drivers, Filled, Mismatch, Servers, Shifts, Slowdown, Visitors } from './Gadgets';
import { Flip, gsap, SplitText, wantsMotion } from './motion';
import s from './landing.module.css';

/** The vision, told with the store's example. */
const ARTICLE = 'https://jaystevenhamilton.medium.com/answers-not-portals-the-vision-behind-armature-4183d7e52f89';

/**
 * One board, and the people who ask it something. The store and the food drive are the demo's own stories and
 * data (capabilities/); the developer's is an example, and the page says so. Together they show that nothing about the board
 * is made for a store. Each scene has its own layout
 * (`.tiles[data-layout]`), with two to four gadgets. To add one, add it here and give it a layout.
 */
const SCENES = [
  {
    id: 'store', who: 'Store owner', source: 'This one is in the demo you can run.',
    question: 'Why was my bill higher this month, and is it related to last week’s slowdown?',
    answer: 'Yes. Your sale brought about 20,000 visitors a day on Dec 8 and 9, and the site slowed down. Scaling added two servers to keep up, and they added USD 84.50 to the bill.',
    title: 'December bill and the slowdown',
    gadgets: [['Charges this month', Charges], ['Site slowdown', Slowdown], ['Visitors by day, thousands', Visitors], ['Automatic scaling', Servers]],
  },
  {
    id: 'release', who: 'Developer', source: 'An illustration, with made up data.',
    question: 'Is my integration ready to release?',
    answer: 'Not yet. 46 of 48 checks pass. The two that fail share one cause: Orders sends the delivery date under a different name than your app expects.',
    title: 'Ready to release?',
    gadgets: [['Checks by system', Checks], ['Why two checks fail', Mismatch]],
  },
  {
    id: 'volunteers', who: 'Volunteer coordinator', source: 'This one is in the demo you can run.',
    question: 'Are we covered for Saturday’s food drive?',
    answer: 'Almost. 22 of 24 places are filled. The 1 pm delivery still needs two drivers, and three people who have driven before are free then.',
    title: 'Saturday’s food drive',
    gadgets: [['Shifts on Saturday', Shifts], ['Places filled', Filled], ['Drivers to ask', Drivers]],
  },
];

/**
 * Plays the scenes on one board. `asked` is the scene in the chat and `shown` the one on the board (null: none yet), so
 * a new question is read while the last answer is still there. The markup is always a finished picture: a timeline sets
 * its own starting state, and undoing it leaves the picture finished.
 */
function useScenes() {
  const stage = useRef(null);
  const playing = useRef(null);
  const running = useRef([]);
  const onBoard = useRef(0);
  const [asked, setAsked] = useState(0);
  const [shown, setShown] = useState(0);
  const [state, setState] = useState('done');

  const find = (selector) => gsap.utils.toArray(selector, stage.current);
  const stop = () => {
    running.current.forEach((undo) => undo());
    running.current = [];
  };
  const timeline = (onComplete) => {
    playing.current = gsap.timeline({ defaults: { ease: 'power3.out' }, onComplete });
    return playing.current;
  };
  const show = (scene) => { onBoard.current = scene; setShown(scene); };

  /** The question, its answer, and the proposal; then the board makes room. */
  const play = (next, onward) => {
    stop();
    flushSync(() => {
      setAsked(next);
      setState('playing');
      if (onBoard.current === next) show(null);
    });
    const chat = `[data-chat="${SCENES[next].id}"] `;
    const question = new SplitText(find(`${chat}[data-question]`), { type: 'words,chars' });
    const answer = new SplitText(find(`${chat}[data-answer]`), { type: 'words' });
    const leaving = find('[data-shell]').slice(SCENES[next].gadgets.length);

    const tl = timeline(() => land(next, onward));
    running.current.push(() => { tl.revert(); question.revert(); answer.revert(); });
    tl.set(find(`${chat}[data-applied]`), { autoAlpha: 0 }, 0)
      .set(find(`${chat}[data-apply]`), { autoAlpha: 1 }, 0)
      .from(find(`${chat}[data-question]`), { autoAlpha: 0, y: 12, duration: 0.3 }, 0.1)
      .from(question.chars, { autoAlpha: 0, duration: 0.01, stagger: 0.018, ease: 'none' }, 0.3)
      .from(answer.words, { autoAlpha: 0, y: 6, duration: 0.35, stagger: 0.032 }, '+=0.3')
      .from(find(`${chat}[data-proposal]`), { autoAlpha: 0, y: 14, duration: 0.5 }, '-=0.1')
      .to(find(`${chat}[data-apply]`), { scale: 0.92, duration: 0.14, yoyo: true, repeat: 1, ease: 'power1.inOut' }, '+=0.5')
      .set(find(`${chat}[data-apply]`), { autoAlpha: 0 })
      .set(find(`${chat}[data-applied]`), { autoAlpha: 1 })
      .addLabel('clear');
    if (onBoard.current !== null) tl.to(find('[data-body], [data-title]'), { autoAlpha: 0, duration: 0.25 }, 'clear');
    if (leaving.length) tl.to(leaving, { autoAlpha: 0, scale: 0.85, duration: 0.35, stagger: 0.06, ease: 'power2.in' }, 'clear');
    stage.current.dataset.ready = '';
  };

  /** The cards that stay move and change size, new ones arrive, and each shows its new content. */
  const land = (next, onward) => {
    const staying = find('[data-shell]').slice(0, SCENES[next].gadgets.length);
    const before = Flip.getState(staying);
    flushSync(() => show(next));
    const last = !onward || next === SCENES.length - 1;
    const tl = timeline(() => (last ? setState('done') : play(next + 1, true)));
    // Flip would revert to where the cards were before, so this one is finished instead.
    running.current.push(() => {
      tl.progress(1, true).kill();
      gsap.set(find('[data-shell]'), { clearProps: 'all' });
    });
    const enter = (selector, from, at) => {
      const targets = typeof selector === 'string' ? find(selector) : selector;
      if (targets.length) tl.from(targets, from, at);
    };
    if (staying.length) tl.add(Flip.from(before, { targets: staying, absolute: true, duration: 0.8, ease: 'expo.inOut' }), 0);
    enter(find('[data-shell]').slice(staying.length), { autoAlpha: 0, scale: 0.85, y: 24, duration: 0.6, stagger: 0.09, ease: 'back.out(1.4)' }, staying.length ? 0.35 : 0);
    enter('[data-title]', { autoAlpha: 0, duration: 0.4 }, 0.4);
    enter('[data-body]', { autoAlpha: 0, duration: 0.4, stagger: 0.08 }, 0.6);
    enter('[data-bar]', { scaleY: 0, duration: 0.7, stagger: 0.05 }, 0.8);
    enter('[data-span]', { scaleX: 0, duration: 0.8, stagger: 0.08 }, 0.8);
    enter('[data-dot]', { scale: 0, duration: 0.35, stagger: 0.025, ease: 'back.out(2)' }, 0.8);
    enter('[data-mark]', { '--mark': 0, duration: 0.6, stagger: 0.12 }, 1.4);
    if (!last) tl.to({}, { duration: 2.4 });
  };

  useEffect(() => {
    if (!wantsMotion()) return undefined;
    // Not in the effect itself: React cannot update the page at once from there.
    const start = gsap.delayedCall(0.2, () => play(0, true));
    return () => { start.kill(); stop(); };
  }, []);

  /** Someone who picks a question sees that one, and the board stays with it. */
  const pick = (scene) => {
    if (wantsMotion()) { play(scene, false); return; }
    setAsked(scene);
    show(scene);
  };
  const press = () => {
    if (state === 'done') { play(0, true); return; }
    playing.current.paused(state === 'playing');
    setState(state === 'playing' ? 'paused' : 'playing');
  };
  return { stage, asked, shown, state, pick, press };
}

export function Hero() {
  const { stage, asked, shown, state, pick, press } = useScenes();
  const board = SCENES[shown];

  return (
    <header className={s.hero}>
      <div className={s.wrap}>
        <h1>Ask a question. Get back a live interface that answers it.</h1>
        <div className={s.lead}>
          <p>
            Armature builds the screen around your question, from whatever services can answer it, and keeps it
            current. Ask something else and the screen changes with you. <Link href={ARTICLE}>Read why I am building it</Link>
          </p>
          <div className={s.actions}>
            <Link className={s.primary} to="/developer/get-started/run-armature-locally">Run it on your machine</Link>
            <Link className={s.secondary} href="https://github.com/jayhamilton/armature">View on GitHub</Link>
          </div>
        </div>
      </div>
      <div className={s.stage} ref={stage}>
        <div className={s.askers} role="group" aria-label="Who is asking">
          {SCENES.map(({ id, who }, at) => (
            <button key={id} type="button" aria-pressed={at === asked} onClick={() => pick(at)}>{who}</button>
          ))}
        </div>
        <div className={s.scene}>
          <div className={s.board}>
            {[0, 1, 2, 3].map((at) => <i key={at} className={s.corner} data-at={at} />)}
            <p className={s.boardTitle}>{board ? <strong key={board.id} data-title>{board.title}</strong> : 'An empty board'}</p>
            <div className={s.tiles} data-layout={board?.id}>
              {/* A card keeps its place in the list from one question to the next, so it can move there. */}
              {board?.gadgets.map(([title, Body], at) => (
                <section key={at} className={`${s.tile} ${s.gadget}`} data-shell>
                  <div key={board.id} data-body><h2>{title}</h2><Body /></div>
                </section>
              ))}
            </div>
          </div>
          <aside className={s.assistant} aria-label="The assistant">
            {SCENES.map(({ id, question, answer, gadgets }, at) => (
              <div key={id} className={s.chat} data-chat={id} data-current={at === asked || undefined}>
                <p className={s.question} data-question>{question}</p>
                <p className={s.answer} data-answer>{answer}</p>
                <div className={s.proposal} data-proposal>
                  <span>A board with {gadgets.length} gadgets</span>
                  <span className={s.swap}>
                    <b data-applied>Applied</b>
                    <b className={s.apply} data-apply aria-hidden="true">Apply</b>
                  </span>
                </div>
              </div>
            ))}
          </aside>
        </div>
        <div className={s.stageFoot}>
          <p>{SCENES[asked].source}</p>
          <button type="button" className={s.replay} onClick={press}>
            {state === 'playing' ? 'Pause' : state === 'paused' ? 'Play' : 'Replay'}
          </button>
        </div>
      </div>
    </header>
  );
}
