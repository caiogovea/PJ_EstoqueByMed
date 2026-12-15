import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';

/** Configura React, a porta local e o proxy das rotas de API e OAuth. */
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  const target = process.env.VITE_API_TARGET || env.VITE_API_TARGET || 'http://localhost:8080';
  return {
    plugins: [react()],
    server: {
      host: '0.0.0.0',
      port: 5173,
      strictPort: true,
      proxy: {
        '/api': { target, changeOrigin: true, secure: false },
        '/oauth2': { target, changeOrigin: true, secure: false },
        '/login/oauth2': { target, changeOrigin: true, secure: false },
      },
    },
  };
});
