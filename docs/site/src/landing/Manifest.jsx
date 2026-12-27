import React from 'react';
import Link from '@docusaurus/Link';
import { gsap, ScrollTrigger, useMotion } from './motion';
import s from './landing.module.css';

/** Shortened from capabilities/fiber/manifest.json. Each line belongs to one part of what the service gains. */
const LINES = [
  [null, '{'],
  [null, '  "id": "fiber",'],
  [null, '  "contributes": {'],
  ['data', '    "endpoints": [{ "address": "/demo/fiber" }],'],
  ['data', '    "events": [{ "type": "connection.degraded" }],'],
  ['data', '    "dataSources": [{ "id": "fiber-connection" }],'],
  ['gadget', '    "gadgets": [{'],
  ['gadget', '      "title": "Connection health",'],
  ['gadget', '      "dataSource": "fiber-connection"'],
  ['gadget', '    }],'],
  ['command', '    "commands": [{'],
  ['command', '      "command": "fiber.openTicket",'],
  ['command', '      "title": "Open a repair ticket"'],
  ['command', '    }],'],
  ['command', '    "menus": { "gadget/header": [{'],
  ['command', '      "command": "fiber.openTicket",'],
  ['command', '      "when": "data.value == Down"'],
  ['command', '    }] },'],
  ['help', '    "help": [{ "slug": "connection-health" }]'],
  [null, '  }'],
  [null, '}'],
];

const PARTS = [
  ['data', 'Data the assistant can answer from', 'Where the service answers, and the event that says something changed. Ask about the fiber line and the assistant reads it here.'],
  ['gadget', 'A gadget in everyone’s library', 'Connection health appears next to the built in charts and tables, in the React app and the Angular app alike.'],
  ['command', 'An action that shows up when it helps', 'Open a repair ticket appears on the gadget while the line is down, and is gone once it is back.'],
  ['help', 'Help in the same place', 'The service’s own page opens in the help panel, and the assistant can quote it.'],
];

export function Manifest() {
  const root = useMotion((el, q) => {
    const lines = q('[data-part]');
    const light = (part) => gsap.to(lines, { opacity: (i) => (lines[i].dataset.part === part ? 1 : 0.28), x: (i) => (lines[i].dataset.part === part ? 6 : 0), duration: 0.35, overwrite: true });
    const all = () => gsap.to(lines, { opacity: 1, x: 0, duration: 0.35, overwrite: true });
    // On a phone the manifest does not stay on screen beside the parts, so it stays whole.
    gsap.matchMedia().add('(min-width: 900px)', () => {
      q('[data-step]').forEach((step) => {
        ScrollTrigger.create({ trigger: step, start: 'top 55%', end: 'bottom 55%', onToggle: ({ isActive }) => {
          step.toggleAttribute('data-active', isActive);
          if (isActive) light(step.dataset.step);
        } });
        gsap.from(step.children, { y: 30, autoAlpha: 0, duration: 0.6, stagger: 0.08, ease: 'power3.out', scrollTrigger: { trigger: step, start: 'top 75%' } });
      });
      ScrollTrigger.create({ trigger: q('[data-steps]')[0], start: 'top 55%', end: 'bottom 55%', onLeave: all, onLeaveBack: all });
    });
  });

  return (
    <section className={`${s.section} ${s.tinted}`} ref={root}>
      <div className={s.wrap}>
        <h2>Add a service with one manifest</h2>
        <p className={s.intro}>
          A service joins by describing itself. There is no new portal to build, and no Armature release to wait for.
        </p>
        <div className={s.manifest}>
          <figure className={s.code}>
            <pre><code>{LINES.map(([part, text], at) => <span key={at} data-part={part ?? 'frame'}>{text}{'\n'}</span>)}</code></pre>
            <figcaption>
              Shortened from the demo’s <Link href="https://github.com/jayhamilton/armature/blob/main/capabilities/fiber/manifest.json">Fiber manifest</Link>
            </figcaption>
          </figure>
          <div data-steps>
            {PARTS.map(([part, title, text]) => (
              <div key={part} className={s.step} data-step={part}><h3>{title}</h3><p>{text}</p></div>
            ))}
            <p className={s.after}><Link to="/developer/extend/write-a-capability">Write a capability</Link></p>
          </div>
        </div>
      </div>
    </section>
  );
}
