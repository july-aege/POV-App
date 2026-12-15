<script setup>
// Vorschau: zeigt 1:1, was das Display zeigt (aus der Tabelle, siehe lib/ledVorschau.js).
// Darunter: Helligkeit, Zoom, Inhalt, Hall-Versatz und der Knopf «Position».
import { ref, watch, onMounted, onUnmounted } from 'vue'
import { zustand, vorschauTabelle, DISPLAY_SEITENVERKEHRT } from '../stores/zustand.js'
import { einstellen, aktualisieren } from '../services/anzeige.js'
import { zeichnen } from '../lib/ledVorschau.js'
import PositionPanel from './PositionPanel.vue'

const leinwand = ref(null)
let beobachter = null

// Zeichnet neu mit den aktuellen Einstellungen (Helligkeit, Versatz, Licht, Modus …)
function neuZeichnen() {
  const c = leinwand.value
  if (!c) return
  zeichnen(c, vorschauTabelle.value, {
    hell: zustand.hell,
    versatz: zustand.versatz,
    rueckwaerts: zustand.rueckwaerts,
    licht: zustand.licht,
    modus: zustand.modus,
    streifenN: zustand.streifenN,
    seitenverkehrt: DISPLAY_SEITENVERKEHRT
  })
}

// Leinwand so gross wie auf dem Bildschirm (mal Pixeldichte, damit es scharf ist)
function groesseAnpassen() {
  const c = leinwand.value
  const g = Math.round(c.clientWidth * (window.devicePixelRatio || 1))
  if (g > 0 && c.width !== g) {
    c.width = c.height = g
    neuZeichnen()
  }
}

onMounted(() => {
  beobachter = new ResizeObserver(groesseAnpassen)
  beobachter.observe(leinwand.value)
  groesseAnpassen()
})
onUnmounted(() => beobachter?.disconnect())

// Neu zeichnen, sobald sich die Tabelle oder eine Einstellung ändert
watch(
  [
    vorschauTabelle,
    () => zustand.hell,
    () => zustand.versatz,
    () => zustand.rueckwaerts,
    () => zustand.licht,
    () => zustand.modus,
    () => zustand.streifenN
  ],
  neuZeichnen
)

// Helligkeit: Vorschau sofort, ESP32 kurz danach
function hellAendern(e) {
  zustand.hell = +e.target.value
  einstellen({ hell: zustand.hell })
}

// Zoom (gilt für den aktuellen Inhalt): Vorschau sofort, Display nach 0,3 s
function zoomAendern(e) {
  zustand.lage = { ...zustand.lage, zoom: +e.target.value }
  aktualisieren()
}
</script>

<template>
  <section class="card">
    <h2>Vorschau</h2>
    <p class="sub">21 LEDs pro Arm, Ø 327 mm</p>

    <div class="preview-wrap">
      <div class="disc" :class="{ off: !zustand.licht }">
        <canvas ref="leinwand"></canvas>
        <span class="rechnet" :class="{ an: zustand.laeuft }" title="wird an das Display gesendet"></span>
        <div class="offmsg">
          <div><span>⏻</span>Lichter aus</div>
        </div>
      </div>
    </div>

    <!-- Helligkeit direkt unter dem Display -->
    <div class="hell" title="Helligkeit der LEDs (mehr Helligkeit = mehr Strom aus dem Akku)">
      <span class="ico">🔅</span>
      <input
        type="range"
        min="0"
        max="100"
        :value="zustand.hell"
        aria-label="Helligkeit"
        @input="hellAendern"
      />
      <span class="ico">🔆</span>
      <b>{{ zustand.hell }} %</b>
    </div>

    <!-- Zoom: kleiner (raus) oder grösser (rein), 100 % = passend -->
    <div class="hell" title="Inhalt kleiner oder grösser machen (100 % = passend)">
      <span class="ico zoom-klein">🔍</span>
      <input
        type="range"
        min="50"
        max="200"
        step="5"
        :value="zustand.lage.zoom"
        aria-label="Zoom"
        @input="zoomAendern"
      />
      <span class="ico">🔍</span>
      <b>{{ zustand.lage.zoom }} %</b>
    </div>

    <div class="preview-meta">
      <span class="tag"
        >Inhalt: <b>{{ zustand.inhalt.name }}</b></span
      >
      <span class="tag"
        >Hall-Versatz: <b>{{ zustand.versatz }}°</b></span
      >
      <PositionPanel />
    </div>
  </section>
</template>
