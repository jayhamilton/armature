import React from 'react';
import Link from '@docusaurus/Link';
import { gsap, useMotion } from './motion';
import { Portals } from './Portals';
import s from './landing.module.css';

/** docs/demo/measurements.json, December 27, 2026. */
const ROWS = [['Different apps to learn', 4, 1], ['Screens to read', 13, 4], ['Clicks', 9, 5], ['Fields to fill in', 8, 3]];

const Units = ({ count, kind }) => (
  <div className={s.units} data-kind={kind}>
    <b>{count}</b>{Array.from({ length: count }, (_, at) => <i key={at} data-unit={kind} />)}
  </div>
);

export function Measured() {
  const root = useMotion((el, q) => {
    q('[data-measure]').forEach((row) => {
      gsap.timeline({ scrollTrigger: { trigger: row, start: 'top 82%' } })
        .from(row.querySelectorAll('[data-unit=portals]'), { scale: 0, duration: 0.35, stagger: 0.035, ease: 'back.out(2)' })
        .from(row.querySelectorAll('[data-unit=armature]'), { scale: 0, duration: 0.45, stagger: 0.06, ease: 'back.out(2)' }, '-=0.1');
    });
  });
  return (
    <section className={s.section} ref={root}>
      <div className={s.wrap}>
        <h2>One question, counted both ways</h2>
        <p className={s.intro}>
          When every service has its own portal, one question can take all of them. We ran the store owner’s question
          through four separate portals and through Armature, on the demo’s data, and counted every step.
        </p>
        <Portals />
        <p className={s.legend}><span data-kind="portals">Four portals</span><span data-kind="armature">Armature</span></p>
        <dl className={s.measures}>
          {ROWS.map(([name, portals, armature]) => (
            <div key={name} data-measure><dt>{name}</dt><dd><Units count={portals} kind="portals" /><Units count={armature} kind="armature" /></dd></div>
          ))}
        </dl>
        <p className={s.fine}>
          This is a scripted demo. A person’s time is estimated at about 52 seconds against 82, not counting the time an
          AI model takes to answer. <Link href="https://github.com/jayhamilton/armature/blob/main/docs/demo/README.md">How it was measured</Link>
        </p>
      </div>
    </section>
  );
}
