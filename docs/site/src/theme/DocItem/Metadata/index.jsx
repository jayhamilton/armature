import React from 'react';
import Head from '@docusaurus/Head';
import Metadata from '@theme-original/DocItem/Metadata';
import { useDoc } from '@docusaurus/plugin-content-docs/client';

/** schema.org types for the topic types the guides use (front matter `topic`, SPEC-DOCS-01). */
const TOPIC_TYPES = { concept: 'TechArticle', task: 'HowTo', reference: 'TechArticle' };

/**
 * Adds JSON-LD to every page, from its front matter (plan, "User guide site": structured for agents). A problem
 * page is a `DefinedTerm` whose `@id` is the problem's `type` URI and whose `termCode` is its stable code. A topic
 * is a `HowTo` (task) or a `TechArticle` (concept, reference), with its audience: people using Armature, or
 * developers.
 */
export default function MetadataWithJsonLd(props) {
  const { frontMatter, metadata } = useDoc();
  const problem = typeof frontMatter.type === 'string' && metadata.id.startsWith('problems/');
  const developer = metadata.permalink.includes('/developer');
  const data = problem
    ? {
        '@context': 'https://schema.org',
        '@type': 'DefinedTerm',
        '@id': frontMatter.type,
        name: frontMatter.title,
        termCode: frontMatter.code,
        description: metadata.description,
        inDefinedTermSet: 'https://jayhamilton.github.io/armature/problems',
      }
    : {
        '@context': 'https://schema.org',
        '@type': TOPIC_TYPES[frontMatter.topic] ?? 'TechArticle',
        ...(frontMatter.topic === 'task' ? { name: metadata.title } : { headline: metadata.title }),
        description: metadata.description,
        audience: { '@type': 'Audience', audienceType: developer ? 'Developers' : 'People using Armature' },
      };
  return (
    <>
      <Metadata {...props} />
      <Head>
        <script type="application/ld+json">{JSON.stringify(data)}</script>
      </Head>
    </>
  );
}
