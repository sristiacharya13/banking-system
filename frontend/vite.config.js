import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const backend = { target: 'http://localhost:8080' };

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    strictPort: true,
    proxy: {
      '/api': backend,
      '/oauth2': backend,
      '/login/oauth2': backend,
      '/logout': backend,
    },
  },
});