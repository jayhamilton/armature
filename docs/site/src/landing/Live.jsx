import React, { useRef, useState } from 'react';
import Link from '@docusaurus/Link';
import { gsap, useMotion, wantsMotion } from './motion';
import s from './landing.module.css';

/** A pinned answer follows its service: the reader cuts the fiber, and the gadget changes on its own. */
export function Live() {
  const [down, setDown] = useState(false);
  const busy = useRef(false);
  const root = useMotion((el, q) => {
    gsap.from(q('[data-in]'), { y: 40, autoAlpha: 0, duration: 0.8, stagger: 0.12, ease: 'power3.out', scrollTrigger: { trigger: el, start: 'top 70%' } });
  });

  const flip = () => {
    if (busy.current) return;
    if (!wantsMotion()) { setDown(!down); return; }
    busy.current = true;
    const q = gsap.utils.selector(root);
    gsap.timeline({ onComplete: () => { busy.current = false; } })
      .set(q('[data-pulse]'), { autoAlpha: 1, left: '0%' })
      .to(q('[data-pulse]'), { left: '100%', duration: 0.7, ease: 'power2.in' })
      .set(q('[data-pulse]'), { autoAlpha: 0 })
      .to(q('[data-value]'), { yPercent: -60, autoAlpha: 0, duration: 0.18, ease: 'power2.in' })
      .add(() => setDown(!down))
      .fromTo(q('[data-value]'), { yPercent: 60 }, { yPercent: 0, autoAlpha: 1, duration: 0.45, ease: 'back.out(2)' }, '+=0.05')
      .fromTo(q('[data-card]'), { scale: 1.03 }, { scale: 1, duration: 0.5, ease: 'power2.out' }, '<');
  };

  return (
    <section className={s.section} ref={root}>
      <div className={`${s.wrap} ${s.split}`}>
        <div>
          <h2>Pin an answer and it stays true</h2>
          <p>
            A pinned answer remembers the question behind it. When the service says something changed, the gadget reads
            it again. Nobody has to refresh a page or ask twice.
          </p>
          <p>Try it: cut the demo’s fiber line and watch the gadget.</p>
          <button type="button" className={s.primary} onClick={flip}>{down ? 'Restore the fiber' : 'Cut the fiber'}</button>
          <p><Link to="/concepts/pinned-answers">How pinned answers work</Link></p>
        </div>
        <div className={s.wire} data-down={down || undefined}>
          <div className={s.service} data-in><strong>Fiber service</strong><code>{down ? 'connection.degraded' : 'connection.restored'}</code></div>
          <div className={s.cable} data-in><i data-pulse /></div>
          <div className={s.card} data-card data-in aria-live="polite">
            <h3>Connection health</h3>
            <p className={s.value} data-value>{down ? 'Down' : 'Good'}</p>
            <p className={s.caption}>Main office fiber</p>
            <div className={s.command} data-on={down || undefined} aria-hidden={!down}>Open a repair ticket</div>
          </div>
        </div>
      </div>
    </section>
  );
}
