import { defineConfig, devices } from '@playwright/test';

/**
 * Takes the user guide's pictures (docs/help/images) from a real host and backend: see guide/README.md. Kept apart
 * from the conformance suite, because it writes files and needs the demo backend.
 */
export default defineConfig({
  testDir: './guide',
  testMatch: '**/*.capture.ts',
  fullyParallel: false,
  workers: 1,
  timeout: 60_000,
  reporter: 'list',
  use: {
    ...devices['Desktop Chrome'],
    baseURL: process.env.ARMATURE_HOST_URL ?? 'http://localhost:4173',
    viewport: { width: 1440, height: 900 },
    deviceScaleFactor: 1.5,
    actionTimeout: 10_000,
  },
});
