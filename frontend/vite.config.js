import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

const backendProxy = {
  target: 'http://localhost:8080',
  changeOrigin: false,
}

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    strictPort: true,
    proxy: {
      '/api': backendProxy,
      '/oauth2': backendProxy,
      '/login': backendProxy,
      '/logout': backendProxy,
    },
  },
})
