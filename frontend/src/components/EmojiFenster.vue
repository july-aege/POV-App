<script setup>
// Fenster mit allen Emojis: Gruppen, Suche (deutsch/englisch), Windows-Emoji-Fenster (Win + .)
import { ref, computed, onMounted, onUnmounted, nextTick } from 'vue'
import { EMOJI_GRUPPEN } from '../data/emojis.js'

const emit = defineEmits(['waehlen', 'schliessen'])

// Daten aufbereiten: [{ name, symbol, emojis: [{ e, suche }] }]
const gruppen = EMOJI_GRUPPEN.map(([name, symbol, liste]) => ({
  name,
  symbol,
  emojis: liste.split('~').map(x => {
    const [e, suche] = x.split('|')
    return { e, suche }
  })
}))

const suche = ref('')
const aktiv = ref(0) // markierte Gruppe oben
const raster = ref(null)
const suchfeld = ref(null)

// Suchergebnis (leer = alle Gruppen anzeigen)
const treffer = computed(() => {
  const q = suche.value.trim().toLowerCase().replace(/ß/g, 'ss')
  if (!q) return null
  return gruppen.flatMap(g => g.emojis.filter(x => x.suche.includes(q)))
})

// Emoji aus dem Windows-Fenster (Win + .) im Suchfeld → direkt übernehmen
function eingabe() {
  const m = suche.value.match(
    /(\p{Extended_Pictographic}|\p{Regional_Indicator})(?:\p{Emoji}|\u200D|\uFE0F)*/u
  )
  if (m) emit('waehlen', m[0])
}

// Klick auf eine Gruppe: dorthin scrollen
function zuGruppe(j) {
  suche.value = ''
  nextTick(() => document.getElementById('eg' + j)?.scrollIntoView({ behavior: 'smooth' }))
  aktiv.value = j
}
// Beim Scrollen die passende Gruppe oben markieren
function gescrollt() {
  if (treffer.value) return
  let a = 0
  gruppen.forEach((_, j) => {
    const h = document.getElementById('eg' + j)
    if (h && h.offsetTop - raster.value.scrollTop < 60) a = j
  })
  aktiv.value = a
}

function taste(e) {
  if (e.key === 'Escape') emit('schliessen')
}
onMounted(() => {
  document.addEventListener('keydown', taste)
  suchfeld.value.focus()
})
onUnmounted(() => document.removeEventListener('keydown', taste))
</script>

<template>
  <div class="modal-bg open" @click.self="emit('schliessen')">
    <div class="modal">
      <div class="modal-head">
        <h2>Alle Emojis</h2>
        <input
          ref="suchfeld"
          v-model="suche"
          placeholder="Suchen (z. B. Herz, Katze, Pizza) …"
          autocomplete="off"
          @input="eingabe"
        />
        <button
          class="iconbtn iconbtn-klein"
          title="Schliessen"
          aria-label="Emoji-Fenster schliessen"
          @click="emit('schliessen')"
        >
          ✕
        </button>
      </div>
      <div class="tabs">
        <button
          v-for="(g, j) in gruppen"
          :key="g.name"
          :title="g.name"
          :aria-label="g.name"
          :class="{ on: aktiv === j && !treffer }"
          @click="zuGruppe(j)"
        >
          {{ g.symbol }}
        </button>
      </div>
      <div ref="raster" class="egrid" @scroll="gescrollt">
        <template v-if="treffer">
          <h4>{{ treffer.length }} Treffer</h4>
          <div class="row">
            <button v-for="x in treffer" :key="x.e" :title="x.suche" @click="emit('waehlen', x.e)">
              {{ x.e }}
            </button>
          </div>
        </template>
        <template v-else>
          <template v-for="(g, j) in gruppen" :key="g.name">
            <h4 :id="'eg' + j">{{ g.name }}</h4>
            <div class="row">
              <button v-for="x in g.emojis" :key="x.e" :title="x.suche" @click="emit('waehlen', x.e)">
                {{ x.e }}
              </button>
            </div>
          </template>
        </template>
      </div>
      <div class="modal-foot">
        Tipp: Mit <kbd>Win</kbd> + <kbd>.</kbd> im Suchfeld öffnet sich das Windows-Emoji-Fenster, das
        gewählte Emoji wird direkt übernommen.
      </div>
    </div>
  </div>
</template>
