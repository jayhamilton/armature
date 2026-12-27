import React, { useLayoutEffect, useRef, useState } from 'react';
import Link from '@docusaurus/Link';
import { gsap, wantsMotion } from './motion';
import s from './landing.module.css';

const CONFIGURE = ['arm:configure', 'Change the board'];
const REMOVE = ['arm:remove', 'Remove'];
const SHARE = ['arm:share', 'Share'];
/** What BoardLinks offers someone with every board permission, state by state. */
const STATES = {
  Draft: [CONFIGURE, SHARE, ['arm:publish', 'Publish'], ['arm:discard', 'Discard draft'], REMOVE],
  Published: [CONFIGURE, SHARE, ['arm:lock', 'Lock board'], ['arm:archive', 'Archive board'], REMOVE],
  Locked: [SHARE, ['arm:unlock', 'Unlock'], REMOVE],
  Archived: [SHARE, REMOVE],
};

/** The same links drive the buttons a person sees and what an agent may do next. */
export function Links() {
  const [state, setState] = useState('Published');
  const root = useRef(null);
  const first = useRef(true);
  useLayoutEffect(() => {
    if (first.current) { first.current = false; return undefined; }
    if (!wantsMotion()) return undefined;
    const context = gsap.context(() => {
      gsap.from('[data-offer]', { autoAlpha: 0, y: 12, duration: 0.4, stagger: 0.05, ease: 'power3.out' });
    }, root);
    return () => context.revert();
  }, [state]);

  return (
    <section className={s.section} ref={root}>
      <div className={s.wrap}>
        <h2>People and agents follow the same rules</h2>
        <p className={s.intro}>
          The server says what is possible right now, as links. A person sees them as buttons and an agent reads them as
          its next steps, so neither can do more than the board and their role allow.
        </p>
        <div className={s.states} role="group" aria-label="The board's state">
          {Object.keys(STATES).map((name) => (
            <button key={name} type="button" aria-pressed={name === state} onClick={() => setState(name)}>{name}</button>
          ))}
        </div>
        <div className={s.pair} aria-live="polite">
          <div className={s.person}>
            <h3>What a person sees</h3>
            <div className={s.buttons}>{STATES[state].map(([, label]) => <span key={state + label} data-offer>{label}</span>)}</div>
          </div>
          <div className={s.agent}>
            <h3>What an agent reads</h3>
            <ul>{STATES[state].map(([relation]) => <li key={state + relation} data-offer>{relation}</li>)}</ul>
          </div>
        </div>
        <p><Link to="/concepts/board-states">Board states, and who may change them</Link></p>
      </div>
    </section>
  );
}
