import React from 'react';
import Head from '@docusaurus/Head';
import Layout from '@theme/Layout';
import { Clients } from '../landing/Clients';
import { Extend } from '../landing/Extend';
import { Hero } from '../landing/Hero';
import { Links } from '../landing/Links';
import { Live } from '../landing/Live';
import { Manifest } from '../landing/Manifest';
import { Measured } from '../landing/Measured';
import { Offline } from '../landing/Offline';
import { Start } from '../landing/Start';
import s from '../landing/landing.module.css';

/** What Armature is, for someone who has never seen it. The online store and the food drive are the demo's; the
 * hero's developer question is an example, and it says so. The counts in Measured come from the demo. */
export default function Home() {
  return (
    <Layout title="Ask a question, get a live interface" description="Armature composes one live board from the services that can answer your question, for people and for AI agents.">
      <Head>
        <link rel="preconnect" href="https://fonts.gstatic.com" crossOrigin="anonymous" />
        <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Roboto+Mono:wght@400;500&family=Roboto:wght@400;500;700;800&display=swap" />
      </Head>
      <main className={s.page}>
        <Hero />
        <Extend />
        <Live />
        <Manifest />
        <Links />
        <Offline />
        <Clients />
        <Measured />
        <Start />
      </main>
    </Layout>
  );
}
