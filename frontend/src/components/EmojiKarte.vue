<script setup>
// Standard-Emojis: antippen = sofort auf dem Display. Letztes Feld «Alle» öffnet alle Emojis.
import { ref } from 'vue'
import { zustand } from '../stores/zustand.js'
import { inhaltSetzen } from '../services/anzeige.js'
import EmojiFenster from './EmojiFenster.vue'

const STANDARD_EMOJIS = [
  '😀',
  '😎',
  '❤️',
  '⭐',
  '🔥',
  '👍',
  '🎉',
  '☀️',
  '🌈',
  '⚡',
  '🍕',
  '⚽',
  '🎵',
  '🚀',
  '🌍'
]
const fensterOffen = ref(false)

function waehlen(e) {
  inhaltSetzen({ art: 'emoji', emoji: e, name: 'Emoji ' + e })
}
</script>

<template>
  <section class="card">
    <h2>Emojis</h2>
    <p class="sub">Antippen, wird sofort auf dem Display angezeigt</p>
    <div class="emoji-grid">
      <button
        v-for="e in STANDARD_EMOJIS"
        :key="e"
        class="emoji"
        :class="{ sel: zustand.inhalt.art === 'emoji' && zustand.inhalt.emoji === e }"
        @click="waehlen(e)"
      >
        {{ e }}
      </button>
      <button class="emoji more" title="Alle Emojis" @click="fensterOffen = true"><b>＋</b>Alle</button>
    </div>
    <EmojiFenster
      v-if="fensterOffen"
      @waehlen="
        e => {
          waehlen(e)
          fensterOffen = false
        }
      "
      @schliessen="fensterOffen = false"
    />
  </section>
</template>
