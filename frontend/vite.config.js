import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// Requests to /api are forwarded to the Spring Boot backend, so no CORS setup is needed.
// Set BACKEND_URL if the backend runs somewhere else, e.g. BACKEND_URL=http://localhost:8081 npm run dev
// base './' so the build works from the GitHub Pages sub-path (/xmas-auction/).
export default defineConfig({
  base: './',
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': process.env.BACKEND_URL ?? 'http://localhost:8080',
    },
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: './src/setupTests.js',
  },
})
