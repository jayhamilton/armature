import React from 'react';
import Head from '@docusaurus/Head';
import Metadata from '@theme-original/DocItem/Metadata';
import { useDoc } from '@docusaurus/plugin-content-docs/client';

/**
 * Adds JSON-LD to every help page, from its front matter (plan, "User guide site": structured for
 * agents). A problem page is a `DefinedTerm` whose `@id` is the problem's `type` URI and whose
 * `termCode` is its stable code; any other page is a `TechArticle`.
 */
export default function MetadataWithJsonLd(props) {
  const { frontMatter, metadata } = useDoc();
  const problem = typeof frontMatter.type === 'string' && metadata.id.startsWith('problems/');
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
    : { '@context': 'https://schema.org', '@type': 'TechArticle', headline: metadata.title, description: metadata.description };
  return (
    <>
      <Metadata {...props} />
      <Head>
        <script type="application/ld+json">{JSON.stringify(data)}</script>
      </Head>
    </>
  );
}
