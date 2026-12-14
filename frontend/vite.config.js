import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// Alle Anfragen an /api gehen an das Spring-Boot-Backend (Port 8080).
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: { '/api': 'http://localhost:8080' }
  }
})
