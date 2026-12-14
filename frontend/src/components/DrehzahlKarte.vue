<script setup>
// Drehzahl live (aus /api/status, jede Sekunde). Klick öffnet die Messwerte von Ziel M2.
import { computed, ref, watch } from 'vue'
import { zustand } from '../stores/zustand.js'
import { messwerteZuruecksetzen } from '../services/anzeige.js'

const s = computed(() => zustand.status)

// Zahlen mit Leerzeichen als Tausendertrennzeichen (1 284 512)
const zahl = w => (w == null ? '–' : Math.round(w).toLocaleString('de-CH').replace(/[’']/g, ' '))

// Verlauf der letzten 12 Drehzahlen für die kleine Kurve
const verlauf = ref([])
watch(
  () => zustand.status,
  st => {
    if (!st) return
    verlauf.value = [...verlauf.value, st.dreht ? st.drehzahl : 0].slice(-12)
  }
)
const kurve = computed(() => {
  const w = verlauf.value
  if (w.length < 2) return ''
  const min = Math.min(...w),
    max = Math.max(...w),
    spanne = max - min || 1
  return w
    .map(
      (v, j) => `${((j / (w.length - 1)) * 120).toFixed(1)},${(30 - ((v - min) / spanne) * 26).toFixed(1)}`
    )
    .join(' ')
})
</script>

<template>
  <details class="rpm">
    <summary>
      <div>
        <div class="live" :class="{ offline: !s?.dreht && !zustand.verbunden }">
          <span class="dot"></span>{{ s?.dreht ? 'Live' : zustand.verbunden ? 'Stillstand' : 'offline' }}
        </div>
        <div>
          <span class="big">{{ s?.dreht ? Math.round(s.drehzahl) : 0 }}</span><span class="unit">U/min</span>
        </div>
      </div>
      <svg class="spark" viewBox="0 0 120 34" preserveAspectRatio="none">
        <polyline :points="kurve" fill="none" stroke="var(--accent)" stroke-width="2" />
      </svg>
      <div class="chev">▾</div>
    </summary>

    <div class="m2">
      <div class="small muted m2-titel">Messwerte Ziel M2 (jede Sekunde vom ESP32)</div>
      <table v-if="s">
        <tr>
          <td>Modus</td>
          <td>{{ s.modus }}</td>
        </tr>
        <tr>
          <td>Stellungen N</td>
          <td>{{ s.n_stellungen }}</td>
        </tr>
        <tr>
          <td>Takt eingestellt / wirklich</td>
          <td>{{ s.takt_khz }} / {{ s.takt_ist_khz }} kHz</td>
        </tr>
        <tr>
          <td>Umdrehungsdauer T</td>
          <td>{{ zahl(s.umdrehung_us) }} µs</td>
        </tr>
        <tr>
          <td>Zeit pro Stellung T/N</td>
          <td>{{ zahl(s.stellung_us) }} µs</td>
        </tr>
        <tr>
          <td>Sendezeit min / mittel / max</td>
          <td>{{ s.sende_min_us }} / {{ Math.round(s.sende_mittel_us) }} / {{ s.sende_max_us }} µs</td>
        </tr>
        <tr>
          <td>Stellungen gesendet</td>
          <td>{{ zahl(s.gesendet) }}</td>
        </tr>
        <tr :class="{ warn: s.zu_spaet > 0 }">
          <td>zu spät</td>
          <td>{{ s.zu_spaet }}</td>
        </tr>
        <tr>
          <td>Hall-Impulse</td>
          <td>{{ zahl(s.hall_impulse) }}</td>
        </tr>
        <tr v-if="!s.dreht">
          <td colspan="2" class="small muted">Stillstand: ESP32 rechnet mit 900 U/min</td>
        </tr>
      </table>
      <p v-else class="small muted">Noch keine Messwerte (ESP32 nicht erreichbar).</p>
      <div class="foot">
        <span class="small muted">{{
          s?.bilder > 1 ? `Animation: Bild ${s.bild_aktuell + 1} von ${s.bilder}` : ''
        }}</span>
        <button class="btn" @click.prevent="messwerteZuruecksetzen">Messwerte zurücksetzen</button>
      </div>
    </div>
  </details>
</template>
