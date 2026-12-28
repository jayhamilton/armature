import React from 'react';
import Link from '@docusaurus/Link';
import s from './landing.module.css';

const GUIDES = [
  ['/tasks/explore-the-demo', 'Explore the demo', 'Sign in as Alice and ask why the bill went up.'],
  ['/concepts/armature-at-a-glance', 'User guide', 'Boards, sharing, the assistant, and every gadget.'],
  ['/developer/extend/ways-to-extend', 'Extend Armature', 'Capabilities for your services, skills for the assistant.'],
  ['/developer', 'Developer guide', 'The architecture, and how to extend it.'],
  ['/developer/api/reference', 'API reference', 'Every endpoint, generated from the code.'],
];

export function Start() {
  return (
    <section className={`${s.section} ${s.tinted}`}>
      <div className={`${s.wrap} ${s.start}`}>
        <div>
          <h2>Try it on your machine</h2>
          <p>
            Start the backend with its demo services and users, then a web app. You need Java 25 and Node 24. The
            assistant runs on a local Ollama model or on Anthropic. There is no hosted version yet.
          </p>
          <pre className={s.shell}><code>{`git clone https://github.com/jayhamilton/armature
cd armature/backend && ./mvnw spring-boot:run`}</code></pre>
          <Link className={s.primary} to="/developer/get-started/run-armature-locally">See every step</Link>
        </div>
        <ul className={s.guides}>
          {GUIDES.map(([to, title, text]) => <li key={to}><Link to={to}><strong>{title}</strong><span>{text}</span></Link></li>)}
        </ul>
      </div>
    </section>
  );
}
