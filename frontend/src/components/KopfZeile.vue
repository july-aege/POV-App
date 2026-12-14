<script setup>
// Kopfzeile: Logo, Verbindung, Lichter an/aus, Hell/Dunkel, Zahnrad (Einstellungen)
import { computed, onMounted } from 'vue'
import { zustand } from '../stores/zustand.js'
import { einstellen } from '../services/anzeige.js'

// Text der Verbindungsanzeige
const verbindung = computed(() =>
  zustand.verbunden
    ? `Verbunden · ESP32 192.168.4.1${zustand.status?.version ? ' · Firmware ' + zustand.status.version : ''}`
    : 'Keine Verbindung zum ESP32'
)

// Lichter an/aus: Firmware v3 kennt «licht» (Tabelle bleibt gespeichert).
// Firmware v2 kennt es nicht: dann Modus «aus» bzw. «bild».
function lichtUmschalten() {
  zustand.licht = !zustand.licht
  if (zustand.status?.version === 'v3') einstellen({ licht: zustand.licht ? 1 : 0 })
  else einstellen({ modus: zustand.licht ? 'bild' : 'aus' })
}

// Dark / Light Mode, wird im Browser gespeichert
function themaSetzen(t) {
  zustand.thema = t
  document.documentElement.dataset.theme = t
  try {
    localStorage.setItem('pov-theme', t)
  } catch {
    /* z. B. privates Fenster: egal */
  }
}
onMounted(() => {
  let t = 'dark'
  try {
    t = localStorage.getItem('pov-theme') || 'dark'
  } catch {
    /* egal */
  }
  themaSetzen(t)
})
</script>

<template>
  <header>
    <div class="logo"><i></i>POV-Display</div>
    <div class="pill" :class="{ getrennt: !zustand.verbunden }">
      <span class="dot"></span>{{ verbindung }}
    </div>
    <div class="spacer"></div>

    <label class="power" title="LEDs ein- / ausschalten">
      <span>{{ zustand.licht ? 'Lichter an' : 'Lichter aus' }}</span>
      <input type="checkbox" :checked="zustand.licht" @change="lichtUmschalten" /><span class="sw"></span>
    </label>
    <button
      class="iconbtn"
      title="Hell / Dunkel umschalten"
      aria-label="Hell / Dunkel umschalten"
      @click="themaSetzen(zustand.thema === 'dark' ? 'light' : 'dark')"
    >
      {{ zustand.thema === 'dark' ? '🌙' : '☀️' }}
    </button>
    <button
      class="iconbtn gear"
      title="Einstellungen"
      aria-label="Einstellungen öffnen"
      @click="zustand.einstellungenOffen = true"
    >
      ⚙️
    </button>
  </header>
</template>
