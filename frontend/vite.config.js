import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// Text, wenn das Spring-Boot-Backend nicht läuft (sonst käme nur «Fehler 500»)
const BACKEND_FEHLT = 'Backend nicht erreichbar – läuft Spring Boot (Port 8080)?'

// Alle Anfragen an /api gehen an das Spring-Boot-Backend (Port 8080).
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        // Backend nicht erreichbar: verständliche Antwort {"fehler": "..."} statt leerem Fehler 500.
        // Das Frontend (api.js) zeigt «fehler» bereits an, dort muss nichts geändert werden.
        configure: proxy => {
          proxy.on('error', (fehler, anfrage, antwort) => {
            if (!antwort || typeof antwort.writeHead !== 'function' || antwort.headersSent) return
            antwort.writeHead(502, { 'Content-Type': 'application/json; charset=utf-8' })
            antwort.end(JSON.stringify({ fehler: BACKEND_FEHLT }))
          })
        }
      }
    }
  }
})
