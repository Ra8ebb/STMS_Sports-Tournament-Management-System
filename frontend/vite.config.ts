/// <reference types="vitest/config" />
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// During development the Vite server proxies /api to the Spring Boot backend, so the browser
// talks to a single origin and no CORS configuration is needed. The proxy drops the Origin header:
// the request is same-origin for the browser, so the backend must not treat it as cross-origin.
const apiProxy = {
  target: process.env.STMS_API_URL ?? 'http://localhost:8080',
  changeOrigin: true,
  configure: (proxy: { on: (event: 'proxyReq', cb: (req: { removeHeader: (name: string) => void }) => void) => void }) => {
    proxy.on('proxyReq', (req) => req.removeHeader('origin'));
  },
};

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: { '/api': apiProxy },
  },
  preview: {
    port: 4173,
    proxy: { '/api': apiProxy },
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/test/setup.ts'],
    include: ['src/**/*.test.{ts,tsx}'],
    css: false,
  },
});
