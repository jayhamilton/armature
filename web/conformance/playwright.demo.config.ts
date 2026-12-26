import { defineConfig, devices } from '@playwright/test';

/**
 * The side by side demo's measurement (SPEC-INC-10, 10e; docs/demo/README.md), kept apart from the conformance
 * suite: it runs one person through the four traditional portals (ARMATURE_PORTALS_URL) and through an Armature host
 * (ARMATURE_HOST_URL), and writes what it measured. Backend calls are stubbed with the mock services' own data, so
 * both sides read the same answers and neither waits on a network.
 */
export default defineConfig({
  testDir: './demo',
  testMatch: '**/*.measure.ts',
  fullyParallel: false,
  workers: 1,
  reporter: 'list',
  use: {
    baseURL: process.env.ARMATURE_HOST_URL ?? 'http://localhost:4173',
    viewport: { width: 1400, height: 900 },
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'], viewport: { width: 1400, height: 900 } } }],
});
