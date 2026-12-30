import React from 'react';
import { Charges, Servers, Slowdown, Visitors } from './Gadgets';
import { gsap, useMotion } from './motion';
import s from './landing.module.css';

/** Each of the demo's services: the portal it could have, and the gadget it becomes. Offsets scatter the portals. */
const TILES = [
  { portal: 'Billing Center', field: 'User ID', hue: '#0f6b4f', from: { x: -14, y: 14, rotation: -4 }, title: 'Charges this month', body: Charges },
  { portal: 'Hosting Status', field: 'Email', hue: '#b4540a', from: { x: 16, y: -12, rotation: 3 }, title: 'Site slowdown', body: Slowdown },
  { portal: 'Traffic Insights', field: 'Username', hue: '#8e2a6b', from: { x: 12, y: 16, rotation: 3 }, title: 'Visitors by day, thousands', body: Visitors },
  { portal: 'Server Manager', field: 'Account email', hue: '#2a6f97', from: { x: -10, y: 4, rotation: -3 }, title: 'Automatic scaling', body: Servers },
];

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

/** Four portals land as four gadgets on one board: what the numbers below count. */
export function Portals() {
  const root = useMotion((el, q) => {
    gsap.timeline({ scrollTrigger: { trigger: el, start: 'top 60%' }, defaults: { ease: 'expo.inOut' } })
      .set(q('[data-portal]'), { autoAlpha: 1 }, 0)
      .set(q('[data-before]'), { autoAlpha: 1 }, 0)
      .set(q('[data-after]'), { autoAlpha: 0 }, 0)
      .set(q('[data-corner]'), { x: (i) => (i % 2 ? 1 : -1) * 24, y: (i) => (i < 2 ? -1 : 1) * 20, autoAlpha: 0 }, 0)
      .fromTo(q('[data-tile]'),
        { autoAlpha: 0, scale: 0.8, x: (i) => TILES[i].from.x, y: (i) => TILES[i].from.y + 30, rotation: (i) => TILES[i].from.rotation * 2 },
        { autoAlpha: 1, scale: 0.92, y: (i) => TILES[i].from.y, rotation: (i) => TILES[i].from.rotation, duration: 0.8, stagger: 0.12, ease: 'back.out(1.4)' }, 0)
      .addLabel('land', '+=1.4')
      .to(q('[data-before]'), { autoAlpha: 0, duration: 0.25 }, 'land')
      .to(q('[data-tile]'), { x: 0, y: 0, rotation: 0, scale: 1, duration: 1, stagger: 0.12 }, 'land')
      .to(q('[data-portal]'), { autoAlpha: 0, duration: 0.35, stagger: 0.12 }, 'land+=0.5')
      .to(q('[data-corner]'), { x: 0, y: 0, autoAlpha: 1, duration: 1 }, 'land+=0.2')
      .to(q('[data-after]'), { autoAlpha: 1, duration: 0.5 }, 'land+=0.9');
  });
  return (
    <div className={s.portals} ref={root}>
      <div className={s.board}>
        {[0, 1, 2, 3].map((at) => <i key={at} className={s.corner} data-corner data-at={at} />)}
        <p className={s.boardTitle}>
          <strong data-after>One question, one board</strong>
          <span data-before className={s.before} aria-hidden="true">Four services, four portals, four sign ins</span>
        </p>
        <div className={s.tiles} data-layout="store">
          {TILES.map(({ portal, field, hue, title, body: Body }) => (
            <div key={title} className={s.tile} data-tile>
              <section className={s.gadget}><h3>{title}</h3><Body /></section>
              <Portal name={portal} field={field} hue={hue} />
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
