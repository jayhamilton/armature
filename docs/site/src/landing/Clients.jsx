import React from 'react';
import Link from '@docusaurus/Link';
import useBaseUrl from '@docusaurus/useBaseUrl';
import { gsap, useMotion } from './motion';
import s from './landing.module.css';

const CLIENTS = [
  ['React and Angular apps', 'The same boards and the same functions in both', 'REST and live events'],
  ['Claude Desktop, GitHub Copilot', 'Read and compose boards from an AI app you already use', 'MCP'],
  ['Other agents', 'Ask for a board on a person’s behalf, never with more access', 'A2A'],
  ['Scripts and services', 'Open APIs, with an error page behind every error', 'REST and webhooks'],
];

export function Clients() {
  const logo = useBaseUrl('/img/logo-light.svg');
  const root = useMotion((el, q) => {
    const tl = gsap.timeline({ scrollTrigger: { trigger: el, start: 'top 65%' } });
    tl.from(q('[data-row]'), { x: -50, autoAlpha: 0, duration: 0.7, stagger: 0.12, ease: 'power3.out' })
      .from(q('[data-line]'), { scaleX: 0, duration: 0.6, stagger: 0.12, ease: 'power2.inOut' }, 0.4)
      .from(q('[data-hub]'), { scale: 0.9, autoAlpha: 0, duration: 0.7, ease: 'back.out(1.6)' }, 0.9);
  });
  return (
    <section className={`${s.section} ${s.deep}`} ref={root}>
      <div className={s.wrap}>
        <h2>One board, whichever way you reach it</h2>
        <div className={s.clients}>
          <ul>
            {CLIENTS.map(([name, text, how]) => (
              <li key={name} data-row><div><h3>{name}</h3><p>{text}</p></div><span>{how}</span><i data-line /></li>
            ))}
          </ul>
          <div className={s.hub} data-hub>
            <img src={logo} alt="" width="72" height="72" />
            <strong>Armature</strong>
            <p>One set of boards, roles, and records of who did what</p>
          </div>
        </div>
        <p><Link to="/developer/extend/copilot-and-codex">Connect Copilot, and what Codex still needs</Link></p>
      </div>
    </section>
  );
}
