import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Where the Spring Boot backend is running
const backend = process.env.BACKEND_URL ?? 'http://localhost:8080';

// The browser only talks to this server. It passes /api and /ws on to the backend,
// so the backend does not need any CORS settings.
const proxy = {
  '/api': { target: backend, changeOrigin: true },
  '/ws': { target: backend, changeOrigin: true, ws: true },
};

export default defineConfig({
  plugins: [react()],
  server: { port: 5173, proxy },
  preview: { port: 5173, proxy },
});
