import React from 'react';
import Link from '@docusaurus/Link';
import { gsap, useMotion } from './motion';
import s from './landing.module.css';

/**
 * How a service extends Armature without a release. The capability (Armature's plugin) is the extension; an assistant
 * skill is an optional part of a trusted capability; the repository's Claude Code skills help someone write one and never
 * run in Armature. The first two snippets are shortened from the demo's hosting capability (capabilities/hosting).
 */
const WAYS = [
  {
    kicker: 'Capability · the extension',
    title: 'A plugin for your service',
    text: 'One JSON manifest adds a service’s data, gadget types, commands, settings, help, and apps to every screen, in the React app and the Angular app alike. Register it while Armature runs; disable it and everything it added goes with it. It works fully on its own: the assistant already answers from its data and help.',
    code: `"contributes": {
  "dataSources": [...],
  "gadgets": [...],
  "commands": [...],
  "help": [...],
  "skills": [...]  // optional
}`,
    links: [['/concepts/capabilities', 'What a capability adds'], ['/developer/extend/write-a-capability', 'Write a capability']],
  },
  {
    kicker: 'Assistant skill · optional',
    title: 'Steps for the assistant, inside a capability',
    text: 'A trusted capability can also carry a SKILL.md, in the open Agent Skills format: the steps someone who knows the service would take. Add one only when the assistant has the right data but uses it in the wrong order; in the demo, Hosting’s skill took slowdown answers from 10 to 16 right of 18. It adds no tool and no permission, and the chat says whose steps it was given.',
    code: `---
name: investigate-slowdown
description: Why is the store slow?
---
1. Read the data view site-speed.
2. Look up the incident and its area.
3. Name the engineer for that area.`,
    links: [['/concepts/assistant-skills', 'Assistant skills'], ['/developer/extend/teach-the-assistant-a-skill', 'Add an assistant skill']],
  },
  {
    kicker: 'Claude Code skills · for building',
    title: 'Help while you write one',
    text: 'The repository’s .claude/skills walk a coding assistant such as Claude Code (or you) through writing a capability, a gadget, or a data source, and check the result. They are tools for the person building, not part of the capability, and Armature never reads them.',
    code: `.claude/skills/
  armature-create-capability/
  armature-add-gadget/
  armature-add-data-source/
  ...`,
    links: [['/developer/extend/ways-to-extend', 'Every way to extend Armature']],
  },
];

export function Extend() {
  const root = useMotion((el, q) => {
    gsap.from(q('[data-way]'), { y: 30, autoAlpha: 0, duration: 0.6, stagger: 0.12, ease: 'power3.out', scrollTrigger: { trigger: el, start: 'top 75%' } });
  });

  return (
    <section className={`${s.section} ${s.tinted}`} ref={root} id="extend">
      <div className={s.wrap}>
        <h2>Extend it with capabilities</h2>
        <p className={s.intro}>
          Armature is built to be extended while it runs. A service plugs in with one capability, and that is the whole
          extension. Skills come in two kinds around it: an assistant skill is an optional part of a capability, and the
          repository’s Claude Code skills help you write one. Nothing needs a change to Armature or a new release.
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
      </div>
    </section>
  );
}
