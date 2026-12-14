<script setup>
// Knopf «Position» mit Feld: links/rechts, oben/unten (in ganzen LEDs) und Zoom.
// Öffnet beim Darüberfahren oder per Klick. Jede Änderung: Vorschau sofort, Display nach 0,3 s.
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { zustand } from '../stores/zustand.js'
import { aktualisieren } from '../services/anzeige.js'

const offen = ref(false)
const box = ref(null)

// Punkt am Knopf, wenn verschoben oder gezoomt
const veraendert = computed(
  () => zustand.lage.posX !== 0 || zustand.lage.posY !== 0 || zustand.lage.zoom !== 100
)

// Text neben den Reglern, z. B. «5 LED rechts (35 mm)»
function posText(wert, plus, minus) {
  if (wert === 0) return 'Mitte'
  return `${Math.abs(wert)} LED ${wert > 0 ? plus : minus} (${Math.abs(wert) * 7} mm)`
}
const zoomText = computed(() => {
  const z = zustand.lage.zoom
  return z === 100 ? '100 % (passend)' : z + (z > 100 ? ' % (rein)' : ' % (raus)')
})

function setzen(feld, wert) {
  zustand.lage[feld] = +wert
  aktualisieren()
}
function zuruecksetzen() {
  zustand.lage = { posX: 0, posY: 0, zoom: 100 }
  aktualisieren()
}

// Klick ausserhalb schliesst das Feld
function aussen(e) {
  if (box.value && !box.value.contains(e.target)) offen.value = false
}
onMounted(() => document.addEventListener('click', aussen))
onUnmounted(() => document.removeEventListener('click', aussen))
</script>

<template>
  <div ref="box" class="posbox" :class="{ offen, verschoben: veraendert }">
    <button
      class="posbtn"
      title="Lage und Grösse von Bild, Emoji, GIF oder Text anpassen"
      @click="offen = !offen"
    >
      <span>✥</span>Position<i class="pdot"></i>
    </button>
    <div class="pospanel">
      <h4>Position und Zoom</h4>
      <p class="hinweis">1 Schritt = 1 LED = 7 mm (21 LEDs pro Arm, Display 2 × 21 LEDs breit)</p>
      <div class="prow">
        <span title="links / rechts">↔</span>
        <input
          type="range"
          min="-21"
          max="21"
          step="1"
          :value="zustand.lage.posX"
          @input="setzen('posX', $event.target.value)"
        />
        <b>{{ posText(zustand.lage.posX, 'rechts', 'links') }}</b>
      </div>
      <div class="prow">
        <span title="oben / unten">↕</span>
        <input
          type="range"
          min="-21"
          max="21"
          step="1"
          :value="zustand.lage.posY"
          @input="setzen('posY', $event.target.value)"
        />
        <b>{{ posText(zustand.lage.posY, 'hoch', 'runter') }}</b>
      </div>
      <div class="prow">
        <span title="Zoom">🔍</span>
        <input
          type="range"
          min="50"
          max="200"
          step="5"
          :value="zustand.lage.zoom"
          @input="setzen('zoom', $event.target.value)"
        />
        <b>{{ zoomText }}</b>
      </div>
      <div class="pfoot">
        <span class="small muted">Gilt für den aktuellen Inhalt</span>
        <button class="btn" @click="zuruecksetzen">Zurücksetzen</button>
      </div>
    </div>
  </div>
</template>
