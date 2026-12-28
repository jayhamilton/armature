import React from 'react';
import Link from '@docusaurus/Link';
import { gsap, ScrollTrigger, useMotion } from './motion';
import s from './landing.module.css';

/** The demo's hosting manifest, shortened (capabilities/hosting). Each line belongs to one part of what the service gains. */
const LINES = [
  [null, '{'],
  [null, '  "id": "hosting",'],
  [null, '  "contributes": {'],
  ['data', '    "endpoints": [{ "address": "/demo/hosting" }],'],
  ['data', '    "events": [{ "type": "site.slowed" }],'],
  ['data', '    "dataSources": [{ "id": "site-speed" }],'],
  ['gadget', '    "gadgets": [{'],
  ['gadget', '      "title": "Site health",'],
  ['gadget', '      "dataSource": "site-speed"'],
  ['gadget', '    }],'],
  ['command', '    "commands": [{'],
  ['command', '      "command": "hosting.openTicket",'],
  ['command', '      "title": "Open a support ticket"'],
  ['command', '    }],'],
  ['command', '    "menus": { "gadget/header": [{'],
  ['command', '      "command": "hosting.openTicket",'],
  ['command', '      "when": "data.value == Slow"'],
  ['command', '    }] },'],
  ['help', '    "help": [{ "slug": "site-health" }],'],
  ['skill', '    "skills": [{'],
  ['skill', '      "name": "investigate-slowdown",'],
  ['skill', '      "words": ["slow", "slowdown", "down"]'],
  ['skill', '    }]'],
  [null, '  }'],
  [null, '}'],
];

const PARTS = [
  ['data', 'Data the assistant can answer from', 'Where the service answers, and the event that says something changed. Ask how the site is doing and the assistant reads it here.'],
  ['gadget', 'A gadget in everyone’s library', 'Site health appears next to the built in charts and tables, in the React app and the Angular app alike.'],
  ['command', 'An action that shows up when it helps', 'Open a support ticket appears on the gadget while the site is slow, and is gone once it recovers.'],
  ['help', 'Help in the same place', 'The service’s own page opens in the help panel, and the assistant can quote it.'],
  ['skill', 'Optional: know how for the assistant', 'Say the site is slow and the assistant is given the hosting team’s steps: what to read, in what order, and who can help. The chat says whose steps they were.'],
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
        <h2>Add a service, and what it knows, with one manifest</h2>
        <p className={s.intro}>
          A capability is Armature’s plugin: a service joins by describing itself. There is no new portal to build, and no Armature release to wait for.
        </p>
        <div className={s.manifest}>
          <figure className={s.code}>
            <pre><code>{LINES.map(([part, text], at) => <span key={at} data-part={part ?? 'frame'}>{text}{'\n'}</span>)}</code></pre>
            <figcaption>
              The demo’s hosting service, shortened. <Link href="https://github.com/jayhamilton/armature/blob/main/capabilities/hosting/manifest.json">Read the whole manifest</Link>.
            </figcaption>
          </figure>
          <div data-steps>
            {PARTS.map(([part, title, text]) => (
              <div key={part} className={s.step} data-step={part}><h3>{title}</h3><p>{text}</p></div>
            ))}
            <p className={s.after}><Link to="/developer/extend/write-a-capability">Write a capability</Link> · <Link to="/developer/extend/teach-the-assistant-a-skill">Add an assistant skill (optional)</Link></p>
          </div>
        </div>
      </div>
    </section>
  );
}
