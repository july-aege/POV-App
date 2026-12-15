<script setup>
// Eigenes Bild oder GIF: Klick oder Drag & Drop, ohne «An Display senden» (wird sofort angezeigt).
// Die letzten 8 Dateien bleiben als Kreise darunter und können wieder gewählt werden.
import { ref } from 'vue'
import { zustand } from '../stores/zustand.js'
import { inhaltSetzen } from '../services/anzeige.js'

const ziehen = ref(false) // true, solange eine Datei über dem Feld ist
const TYPEN = ['image/png', 'image/jpeg', 'image/gif']
let zaehler = 0

function dateiLaden(datei) {
  if (!datei) return
  if (!TYPEN.includes(datei.type)) {
    zustand.meldung = 'Nur PNG, JPG oder GIF.'
    return
  }
  const eintrag = {
    id: ++zaehler,
    name: datei.name,
    url: URL.createObjectURL(datei), // Adresse im Browser, für Kreis und Vorschau
    gif: datei.type === 'image/gif',
    datei // Originaldatei, geht so ans Backend
  }
  zustand.zuletzt.unshift(eintrag)
  while (zustand.zuletzt.length > 8) URL.revokeObjectURL(zustand.zuletzt.pop().url)
  waehlen(eintrag)
}

function waehlen(eintrag) {
  inhaltSetzen({ art: eintrag.gif ? 'gif' : 'bild', datei: eintrag, name: eintrag.name })
}

function fallenLassen(e) {
  ziehen.value = false
  dateiLaden(e.dataTransfer.files[0])
}
</script>

<template>
  <section class="card">
    <h2>Eigenes Bild oder GIF</h2>
    <p class="sub">Wird nach dem Hochladen direkt angezeigt</p>

    <label
      class="drop"
      :class="{ over: ziehen }"
      @dragenter.prevent="ziehen = true"
      @dragover.prevent="ziehen = true"
      @dragleave.prevent="ziehen = false"
      @drop.prevent="fallenLassen"
    >
      <input
        type="file"
        accept="image/png,image/jpeg,image/gif"
        @change="
          e => {
            dateiLaden(e.target.files[0])
            e.target.value = ''
          }
        "
      />
      <div class="ico">⬆️</div>
      <div>
        <b>Datei hierher ziehen oder klicken</b>
        <span class="small muted">PNG, JPG oder GIF (animiert) · Bilder werden quadratisch zugeschnitten, GIFs ganz eingepasst</span>
      </div>
    </label>

    <template v-if="zustand.zuletzt.length">
      <div class="recent">
        <button
          v-for="x in zustand.zuletzt"
          :key="x.id"
          class="thumb"
          :title="x.name"
          :aria-label="x.name"
          :class="{ sel: zustand.inhalt.datei?.id === x.id }"
          :style="{ backgroundImage: `url(${x.url})` }"
          @click="waehlen(x)"
        >
          <span v-if="x.gif" class="badge">GIF</span>
        </button>
      </div>
      <p class="small muted recent-titel">Zuletzt hochgeladen</p>
    </template>
  </section>
</template>
