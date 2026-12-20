# 28. HAL links are assembled in house, not with Spring HATEOAS models

## Status

Accepted (SPEC-INC-02, decision 3, taken under ADR-0025). Refines ADR-0004.

## Context and Problem Statement

ADR-0004 chose plain HAL with state gated links, and the plan names Spring HATEOAS assemblers as the
way to build them. Armature's representations are TMF 630 records: `fields` selection, filtering, and
JSON Patch all work on their JSON as it is. How should `_links` be added to them?

## Considered Options

1. Spring HATEOAS: wrap each representation in a `RepresentationModel` and render HAL with its
   serializers.
2. In house: a `_links` member on each representation record, filled by one assembler per resource.

## Decision Outcome

Chosen option: "In house," because Spring HATEOAS models change how every response renders (its own
HAL serializer, `application/hal+json` negotiation, `_embedded` collections), which would have to be
reconciled with TMF 630 `fields` selection and the list format the hosts and the conformance suite
already read. A plain HAL `_links` object is a few lines to write, and the format is exactly the one
ADR-0004 chose.

### Consequences

- Good: no new dependency; every response keeps its shape and gains `_links`; `fields=_links` works.
- Good: `BoardLinks` is the one place that decides links, and it asks the same questions as the
  service (lifecycle, `AccessPolicy`), so links and enforcement cannot disagree.
- Bad: CURIEs, `self`, and link objects are built by hand. If Armature later needs `_embedded`,
  templated links in bulk, or HAL-FORMS, adopting Spring HATEOAS is reconsidered then.

## More Information

`docs/api/link-relations.md`; `BoardLinks`; `BoardLifecycleApiTest`.
