<script setup>
// Text: höchstens MAX_ZEICHEN Zeichen. «Anzeigen» oder Enter zeigt ihn auf dem Display.
// Grösse und Umbruch rechnet lib/text.js. Farbe: feste Farben oder eigener Farbwähler.
import { ref, computed } from 'vue'
import { zustand } from '../stores/zustand.js'
import { inhaltSetzen, aktualisieren } from '../services/anzeige.js'
import { MAX_ZEICHEN } from '../lib/text.js'
import FarbWaehler from './FarbWaehler.vue'

const eingabe = ref('HALLO IDPA')
const FARBEN = ['#ffe66b', '#ffffff', '#ff5d6c', '#3ee0c5', '#7b8cff']
const eigeneFarbe = ref(false) // true = Farbe aus dem Farbwähler
const waehlerOffen = ref(false)

const anzahl = computed(() => eingabe.value.length)
const groesse = computed(() => {
  if (zustand.inhalt.art !== 'text') return '–'
  const z = zustand.textZeilen.length
  if (!z) return 'leer'
  const zoom = zustand.lage.zoom
  return `${z} ${z === 1 ? 'Zeile' : 'Zeilen'}, ${zoom === 100 ? 'maximale Grösse' : 'Zoom ' + zoom + ' %'}`
})

function anzeigen() {
  if (!eingabe.value.trim()) return
  inhaltSetzen({ art: 'text', text: eingabe.value, name: 'Text' })
}

// Neue Farbe: ist gerade Text auf dem Display, gleich neu zeichnen und senden
function farbeSetzen(f, eigene) {
  zustand.textFarbe = f
  eigeneFarbe.value = eigene
  if (zustand.inhalt.art === 'text') aktualisieren()
}

// Regenbogen-Kreis: Farbwähler öffnen bzw. schliessen, eigene Farbe gilt als gewählt
function eigeneFarbeUmschalten() {
  waehlerOffen.value = !waehlerOffen.value
  eigeneFarbe.value = true
}
</script>

<template>
  <section class="card card-relativ">
    <h2>Text</h2>
    <p class="sub">Schrift passt sich automatisch an, zu lange Zeilen werden umgebrochen</p>

    <div class="textrow">
      <div class="textin">
        <input
          v-model="eingabe"
          type="text"
          :maxlength="MAX_ZEICHEN"
          placeholder="Text eingeben …"
          autocomplete="off"
          @keydown.enter="anzeigen"
        />
        <span class="count" :class="{ voll: anzahl >= MAX_ZEICHEN }">{{ anzahl }} / {{ MAX_ZEICHEN }}</span>
      </div>
      <button class="btn primary" @click="anzeigen">Anzeigen</button>
    </div>
    <div class="meter"><i :style="{ width: (anzahl / MAX_ZEICHEN) * 100 + '%' }"></i></div>

    <div class="hint">
      <span>Max. {{ MAX_ZEICHEN }} Zeichen (3 Zeilen × 5 Zeichen)</span>
      <span
        >Grösse: <b>{{ groesse }}</b></span
      >
      <div class="swatches">
        <span>Farbe</span>
        <button
          v-for="f in FARBEN"
          :key="f"
          class="sw-c"
          :style="{ background: f }"
          :aria-label="'Farbe ' + f"
          :class="{ sel: !eigeneFarbe && zustand.textFarbe === f }"
          @click="farbeSetzen(f, false)"
        ></button>
        <button
          class="rainbow"
          :class="{ sel: eigeneFarbe }"
          :style="{ '--pick': zustand.textFarbe }"
          title="Eigene Farbe wählen"
          aria-label="Eigene Farbe wählen"
          @click.stop="eigeneFarbeUmschalten"
        >
          <i></i>
        </button>
      </div>
    </div>

    <FarbWaehler
      v-if="waehlerOffen"
      :farbe="zustand.textFarbe"
      @farbe="f => farbeSetzen(f, true)"
      @schliessen="waehlerOffen = false"
    />
  </section>
</template>
