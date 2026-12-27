import React from 'react';
import Link from '@docusaurus/Link';
import { gsap, useMotion } from './motion';
import s from './landing.module.css';

function Device({ name, id }) {
  return (
    <div className={s.device} data-device={id}>
      <p><strong>{name}</strong><span className={s.status}><em data-off aria-hidden="true">Offline</em><em data-on>Synced</em></span></p>
      <div className={s.mini}>
        <i data-a className={s.wide} /><i data-b /><i data-c /><i data-new className={s.fresh} />
      </div>
    </div>
  );
}

/** A change made with no network waits, then reaches the other device. */
export function Offline() {
  const root = useMotion((el, q) => {
    const laptop = '[data-device=laptop] ';
    const phone = '[data-device=phone] ';
    gsap.timeline({ scrollTrigger: { trigger: el, start: 'top 60%' }, defaults: { ease: 'power3.inOut' } })
      .set(q('[data-new]'), { autoAlpha: 0, scale: 0.6 })
      .set(q(`${laptop}[data-off]`), { autoAlpha: 1 })
      .set(q(`${laptop}[data-on]`), { autoAlpha: 0 })
      .set(q('[data-link]'), { scaleX: 0 })
      .to(q(`${laptop}[data-new]`), { autoAlpha: 1, scale: 1, duration: 0.6, ease: 'back.out(1.8)' }, 0.8)
      .to(q('[data-link]'), { scaleX: 1, duration: 0.7 }, 2.2)
      .to(q(`${laptop}[data-off]`), { autoAlpha: 0, duration: 0.2 }, 2.5)
      .to(q(`${laptop}[data-on]`), { autoAlpha: 1, duration: 0.2 }, 2.6)
      .to(q(`${phone}[data-new]`), { autoAlpha: 1, scale: 1, duration: 0.6, ease: 'back.out(1.8)' }, 2.9);
  });
  return (
    <section className={s.section} ref={root}>
      <div className={`${s.wrap} ${s.split} ${s.flipped}`}>
        <div className={s.devices} role="img" aria-label="A gadget added on a laptop while offline appears on a phone once the laptop is back online">
          <Device name="Laptop" id="laptop" />
          <i className={s.link} data-link />
          <Device name="Phone" id="phone" />
        </div>
        <div>
          <h2>Keep working when the network drops</h2>
          <p>
            Your boards live in your browser first. Changes wait while you are offline, go out when you are back, and
            show up on your other devices. If someone changed the same board, Armature asks what to keep.
          </p>
          <p><Link to="/concepts/working-offline-and-sync">Working offline and sync</Link></p>
        </div>
      </div>
    </section>
  );
}
