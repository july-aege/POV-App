<script setup>
// ============================================================================
//  App.vue  –  Aufbau der Startseite (wie Mockup_Startseite.html)
//    Kopfzeile | links: Vorschau + Drehzahl | rechts: Emojis, Bild/GIF, Text
//    dazu das Seitenfenster «Einstellungen» und Meldungen unten
// ============================================================================
import { onMounted, onUnmounted, watch } from 'vue'
import { zustand } from './stores/zustand.js'
import { aktualisieren, statusLaden } from './services/anzeige.js'
import KopfZeile from './components/KopfZeile.vue'
import VorschauKarte from './components/VorschauKarte.vue'
import DrehzahlKarte from './components/DrehzahlKarte.vue'
import EmojiKarte from './components/EmojiKarte.vue'
import BildKarte from './components/BildKarte.vue'
import TextKarte from './components/TextKarte.vue'
import EinstellungenPanel from './components/EinstellungenPanel.vue'

let statusTimer = null

onMounted(() => {
  aktualisieren(false) // Start: «HALLO IDPA» nur in der Vorschau, nichts senden
  statusLaden() // Status sofort und dann jede Sekunde
  statusTimer = setInterval(statusLaden, 1000)
})
onUnmounted(() => clearInterval(statusTimer))

// Einstellungen-Fenster: Klasse am <body> (wie im Mockup), damit das Seitenfenster einfährt
watch(
  () => zustand.einstellungenOffen,
  offen => document.body.classList.toggle('einst', offen)
)

// Escape schliesst das Einstellungen-Fenster
function taste(e) {
  if (e.key === 'Escape') zustand.einstellungenOffen = false
}
onMounted(() => document.addEventListener('keydown', taste))
onUnmounted(() => document.removeEventListener('keydown', taste))
</script>

<template>
  <KopfZeile />

  <!-- Fehlermeldung (z. B. ESP32 nicht erreichbar). Breiter Bildschirm: schwebt unten.
       Schmaler Bildschirm (Handy): steht unter der Kopfzeile und verdeckt nichts (siehe style.css). -->
  <div v-if="zustand.meldung" class="meldung" role="status">
    <span>⚠️ {{ zustand.meldung }}</span>
    <button title="Schliessen" aria-label="Meldung schliessen" @click="zustand.meldung = ''">✕</button>
  </div>

  <main>
    <!-- Linke Spalte: Vorschau und Drehzahl bleiben beim Scrollen sichtbar -->
    <div class="col">
      <div class="col sticky">
        <VorschauKarte />
        <DrehzahlKarte />
      </div>
    </div>

    <!-- Rechte Spalte: Inhalte -->
    <div class="col">
      <EmojiKarte />
      <BildKarte />
      <TextKarte />
    </div>
  </main>

  <EinstellungenPanel />
</template>
