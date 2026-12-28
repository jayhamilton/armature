import React from 'react';
import Link from '@docusaurus/Link';
import { gsap, useMotion } from './motion';
import s from './landing.module.css';

/**
 * The two ways a service extends Armature without a release: a capability (Armature's plugin) and the skills a trusted
 * capability teaches the assistant. Both snippets are shortened from the demo's hosting capability (capabilities/hosting).
 */
const WAYS = [
  {
    kicker: 'Capabilities',
    title: 'Plugins for your services',
    text: 'One JSON manifest adds a service’s data, gadget types, commands, settings, help, and apps to every screen, in the React app and the Angular app alike. Register it while Armature runs; disable it and everything it added goes with it.',
    code: `"contributes": {
  "dataSources": [...],
  "gadgets": [...],
  "commands": [...],
  "help": [...],
  "skills": [...]
}`,
    links: [['/concepts/capabilities', 'What a capability adds'], ['/developer/extend/write-a-capability', 'Write a capability']],
  },
  {
    kicker: 'Skills',
    title: 'Know how for the assistant',
    text: 'A trusted capability can bring a SKILL.md, in the open Agent Skills format: the steps someone who knows the service would take. The assistant is given them only for the requests that call for them, gains no tool and no permission, and the chat says whose steps it was given.',
    code: `---
name: investigate-slowdown
description: Finds out why the store is slow
---
1. Read the data view site-speed.
2. Look up the incident and its area.
3. Name the engineer for that area.`,
    links: [['/concepts/assistant-skills', 'Skills for the assistant'], ['/developer/extend/teach-the-assistant-a-skill', 'Teach the assistant a skill']],
  },
];

export function Extend() {
  const root = useMotion((el, q) => {
    gsap.from(q('[data-way]'), { y: 30, autoAlpha: 0, duration: 0.6, stagger: 0.12, ease: 'power3.out', scrollTrigger: { trigger: el, start: 'top 75%' } });
  });

  return (
    <section className={`${s.section} ${s.tinted}`} ref={root} id="extend">
      <div className={s.wrap}>
        <h2>Extend it with capabilities and skills</h2>
        <p className={s.intro}>
          Armature is built to be extended while it runs. A service brings what people see through a capability, and what
          the assistant should know through a skill. Neither needs a change to Armature or a new release.
        </p>
        <div className={s.ways}>
          {WAYS.map(({ kicker, title, text, code, links }) => (
            <article key={kicker} className={s.way} data-way>
              <p className={s.kicker}>{kicker}</p>
              <h3>{title}</h3>
              <p>{text}</p>
              <pre><code>{code}</code></pre>
              <ul>{links.map(([to, label]) => <li key={to}><Link to={to}>{label}</Link></li>)}</ul>
            </article>
          ))}
        </div>
        <p className={s.fine}>
          Writing one? The repository’s Claude Code skills, such as <code>armature-create-capability</code>, walk a coding
          assistant (or you) through each step. <Link to="/developer/extend/ways-to-extend">Every way to extend Armature</Link>
        </p>
      </div>
    </section>
  );
}
