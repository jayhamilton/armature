import type { EndpointResource } from '@armature/core';

export type EndpointAuthType = EndpointResource['authType'];

export const ENDPOINT_AUTH_TYPES: { value: EndpointAuthType; label: string }[] = [
  { value: 'none', label: 'None' },
  { value: 'header', label: 'API key header' },
  { value: 'basic', label: 'Basic auth' },
];
