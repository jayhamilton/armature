import { resolve } from 'node:path';
import { defineConfig } from 'vite';

/**
 * Four portals, one page each, as four separate teams would ship them (SPEC-INC-10, 10e). They read the same mock
 * service APIs Armature reads, through this server's own address.
 */
const backend = process.env.ARMATURE_BACKEND_URL ?? 'http://localhost:8080';
const proxy = { '^/demo/': { target: backend } };

export default defineConfig({
  build: {
    rollupOptions: {
      input: {
        index: resolve(import.meta.dirname, 'index.html'),
        hosting: resolve(import.meta.dirname, 'hosting/index.html'),
        traffic: resolve(import.meta.dirname, 'traffic/index.html'),
        servers: resolve(import.meta.dirname, 'servers/index.html'),
        billing: resolve(import.meta.dirname, 'billing/index.html'),
      },
    },
  },
  server: { port: 4400, proxy },
  preview: { port: 4400, proxy },
});
