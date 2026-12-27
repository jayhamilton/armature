import React, { useRef, useState } from 'react';
import Link from '@docusaurus/Link';
import { gsap, SplitText, useMotion } from './motion';
import s from './landing.module.css';

/** The demo's own data (web/conformance/fixtures/demo): 5G data in GB, Dec 1 to 10. */
const USAGE = [0.3, 0.2, 0.4, 0.3, 0.5, 0.2, 0.3, 18.4, 21.7, 0.4];
const CHARGES = [['Fiber', '120.00'], ['5G', '35.00'], ['Device Management', '15.00'], ['5G data overage', '84.50']];
const outage = (index) => index === 7 || index === 8;

/** Each service: the portal it has today, and the gadget it becomes. Offsets scatter the portals over the stage. */
const TILES = [
  { portal: 'MyBill', field: 'User ID', hue: '#0f6b4f', from: { x: -14, y: 20, rotation: -5 }, title: 'Charges this month', body: Charges },
  { portal: 'FiberNet Customer Center', field: 'Email', hue: '#b4540a', from: { x: 120, y: -26, rotation: 4 }, title: 'Fiber outages', body: Outage },
  { portal: '5G Business Hub', field: 'Username', hue: '#8e2a6b', from: { x: 64, y: 34, rotation: 3 }, title: '5G data by day', body: Usage },
  { portal: 'DeviceCare', field: 'Account email', hue: '#2a6f97', from: { x: 250, y: 6, rotation: -4 }, title: 'Router failover', body: Routers },
];

function Charges() {
  return (
    <ul className={s.charges}>
      {CHARGES.map(([name, amount], at) => (
        <li key={name} data-mark={at === 3 || undefined}><span>{name}</span><span>{amount}</span></li>
      ))}
    </ul>
  );
}

function Outage() {
  return (
    <div className={s.outage}>
      <strong>31 h 28 min</strong>
      <div className={s.track}><i data-span /></div>
      <p><span data-mark>Dec 8, 09:12</span><span data-mark>Dec 9, 16:40</span></p>
    </div>
  );
}

function Usage() {
  return (
    <div className={s.usage} role="img" aria-label="5G data by day: under 1 GB on most days, 18.4 GB on Dec 8 and 21.7 GB on Dec 9">
      {USAGE.map((gb, at) => (
        <span key={at} data-hot={outage(at) || undefined}>
          <i data-bar style={{ '--share': Math.max(0.03, gb / 21.7) }} />
          <b>{at + 1}</b>
        </span>
      ))}
    </div>
  );
}

function Routers() {
  return (
    <ul className={s.routers}>
      {['Main office router', 'Warehouse router'].map((name) => (
        <li key={name}><span>{name}</span><em data-mark>On 5G, Dec 8 to 9</em></li>
      ))}
    </ul>
  );
}

function Portal({ name, field, hue }) {
  return (
    <div className={s.portal} data-portal aria-hidden="true" style={{ '--hue': hue }}>
      <div className={s.portalBar}>{name}</div>
      <div className={s.portalForm}>
        <span>{field}</span><i />
        <span>Password</span><i />
        <b>Sign in</b>
      </div>
    </div>
  );
}

export function Hero() {
  const timeline = useRef(null);
  const [state, setState] = useState('done');

  const stage = useMotion((root, q) => {
    const question = new SplitText(q('[data-question]'), { type: 'words,chars' });
    const answer = new SplitText(q('[data-answer]'), { type: 'words' });
    const spread = Math.min(1, root.clientWidth / 1160);
    const tl = gsap.timeline({ delay: 0.3, defaults: { ease: 'power3.out' }, onStart: () => setState('playing'), onComplete: () => setState('done') });
    timeline.current = tl;

    // Four portals, each in its own corner.
    tl.set(q('[data-after]'), { autoAlpha: 0 }, 0)
      .set(q('[data-portal]'), { autoAlpha: 1 }, 0)
      .set(q('[data-corner]'), { x: (i) => (i % 2 ? 1 : -1) * 34, y: (i) => (i < 2 ? -1 : 1) * 26, autoAlpha: 0 }, 0)
      .set(question.chars, { autoAlpha: 0 }, 0)
      .set(answer.words, { autoAlpha: 0, y: 6 }, 0)
      .fromTo(q('[data-tile]'),
        { autoAlpha: 0, scale: 0.8, x: (i) => TILES[i].from.x * spread, y: (i) => TILES[i].from.y + 40, rotation: (i) => TILES[i].from.rotation * 2 },
        { autoAlpha: 1, scale: 0.9, y: (i) => TILES[i].from.y, rotation: (i) => TILES[i].from.rotation, duration: 0.8, stagger: 0.12, ease: 'back.out(1.4)' }, 0)
      .fromTo(q('[data-before]'), { autoAlpha: 0 }, { autoAlpha: 1, duration: 0.5 }, 0.5)
      // One question, and its answer.
      // The portals make room for the assistant.
      .to(q('[data-tile]'), { x: (i) => Math.min(TILES[i].from.x, 14) * spread, duration: 0.8, ease: 'power3.inOut' }, 1.3)
      .fromTo(q('[data-assistant]'), { autoAlpha: 0, x: 60 }, { autoAlpha: 1, x: 0, duration: 0.7 }, 1.5)
      .to(question.chars, { autoAlpha: 1, duration: 0.01, stagger: 0.018, ease: 'none' }, 2)
      .to(answer.words, { autoAlpha: 1, y: 0, duration: 0.35, stagger: 0.032 }, '+=0.35')
      .fromTo(q('[data-proposal]'), { autoAlpha: 0, y: 14 }, { autoAlpha: 1, y: 0, duration: 0.5 }, '-=0.1')
      .fromTo(q('[data-apply]'), { autoAlpha: 1 }, { scale: 0.92, duration: 0.14, yoyo: true, repeat: 1, ease: 'power1.inOut' }, '+=0.6')
      .set(q('[data-apply]'), { autoAlpha: 0 })
      .set(q('[data-applied]'), { autoAlpha: 1 })
      // The corners close, and the portals land as gadgets on one board.
      .addLabel('land')
      .to(q('[data-before]'), { autoAlpha: 0, duration: 0.25 }, 'land')
      .to(q('[data-tile]'), { x: 0, y: 0, rotation: 0, scale: 1, duration: 1, stagger: 0.12, ease: 'expo.inOut' }, 'land')
      .to(q('[data-portal]'), { autoAlpha: 0, duration: 0.35, stagger: 0.12 }, 'land+=0.5')
      .to(q('[data-corner]'), { x: 0, y: 0, autoAlpha: 1, duration: 1, ease: 'expo.inOut' }, 'land+=0.2')
      .to(q('[data-title]'), { autoAlpha: 1, duration: 0.5 }, 'land+=0.9')
      // The dates line up.
      .fromTo(q('[data-bar]'), { scaleY: 0 }, { scaleY: 1, duration: 0.7, stagger: 0.05 }, 'land+=1')
      .fromTo(q('[data-span]'), { scaleX: 0 }, { scaleX: 1, duration: 0.8 }, 'land+=1')
      .from(q('[data-mark]'), { '--mark': 0, duration: 0.6, stagger: 0.12 }, 'land+=1.6');
    root.dataset.ready = '';
  });

  const press = () => {
    const tl = timeline.current;
    if (!tl) return;
    if (state === 'playing') { tl.pause(); setState('paused'); }
    else if (state === 'paused') { tl.play(); setState('playing'); }
    else { tl.restart(); setState('playing'); }
  };

  return (
    <header className={s.hero}>
      <div className={s.wrap}>
        <h1>Ask a question. Get back a live interface that answers it.</h1>
        <div className={s.lead}>
          <p>
            Every service you use has its own portal. Armature puts their answers on one board, composed for the
            question in front of you, and keeps it current.
          </p>
          <div className={s.actions}>
            <Link className={s.primary} to="/developer/get-started/run-armature-locally">Run it on your machine</Link>
            <Link className={s.secondary} href="https://github.com/jayhamilton/armature">View on GitHub</Link>
          </div>
        </div>
      </div>
      <div className={s.stage} ref={stage}>
        <div className={s.scene}>
          <div className={s.board}>
            {[0, 1, 2, 3].map((at) => <i key={at} className={s.corner} data-corner data-at={at} />)}
            <p className={s.boardTitle}>
              <strong data-title data-after>December bill and the outage</strong>
              <span data-before className={s.before} aria-hidden="true">Four services, four portals, four sign ins</span>
            </p>
            <div className={s.tiles}>
              {TILES.map(({ portal, field, hue, title, body: Body }) => (
                <div key={title} className={s.tile} data-tile>
                  <section className={s.gadget}><h2>{title}</h2><Body /></section>
                  <Portal name={portal} field={field} hue={hue} />
                </div>
              ))}
            </div>
          </div>
          <aside className={s.assistant} data-assistant aria-label="The assistant">
            <p className={s.question} data-question>Why was my bill higher this month, and is it related to last week’s fiber outage?</p>
            <p className={s.answer} data-answer>
              Yes. Your fiber was down from Dec 8 to Dec 9, so the routers moved to 5G. The extra 5G data added
              USD 84.50 to the bill.
            </p>
            <div className={s.proposal} data-proposal>
              <span>A board with 4 gadgets</span>
              <span className={s.swap}>
                <b data-applied data-after>Applied</b>
                <b className={s.apply} data-apply aria-hidden="true">Apply</b>
              </span>
            </div>
          </aside>
        </div>
        <button type="button" className={s.replay} onClick={press}>
          {state === 'playing' ? 'Pause' : state === 'paused' ? 'Play' : 'Replay'}
        </button>
      </div>
    </header>
  );
}

