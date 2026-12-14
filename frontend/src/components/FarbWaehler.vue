<script setup>
// Farbwähler: Regenbogenfeld (Sättigung/Helligkeit), Farbton-Leiste, Hex-Feld und Pipette.
// Farben im HSV-Modell: h = Farbton 0–360°, s = Sättigung 0–1, v = Helligkeit 0–1.
import { reactive, computed, onMounted, onUnmounted, ref } from 'vue'

const props = defineProps({ farbe: { type: String, required: true } })
const emit = defineEmits(['farbe', 'schliessen'])

const box = ref(null)
const pk = reactive({ h: 52, s: 0.58, v: 1 })
const hatPipette = 'EyeDropper' in window // Pipette gibt es nur in Chrome und Edge

// HSV → Hex (#RRGGBB)
function hsvZuHex(h, s, v) {
  const f = nn => {
    const k = (nn + h / 60) % 6
    return v - v * s * Math.max(0, Math.min(k, 4 - k, 1))
  }
  return (
    '#' +
    [f(5), f(3), f(1)]
      .map(x =>
        Math.round(x * 255)
          .toString(16)
          .padStart(2, '0')
      )
      .join('')
      .toUpperCase()
  )
}
// Hex → HSV (null, wenn kein gültiger Wert)
function hexZuHsv(hex) {
  const m = /^#?([0-9a-f]{6})$/i.exec(hex)
  if (!m) return null
  const zahl = parseInt(m[1], 16)
  const r = (zahl >> 16) / 255,
    g = ((zahl >> 8) & 255) / 255,
    b = (zahl & 255) / 255
  const max = Math.max(r, g, b),
    diff = max - Math.min(r, g, b)
  let h = 0
  if (diff)
    h =
      max === r
        ? 60 * (((g - b) / diff) % 6)
        : max === g
          ? 60 * ((b - r) / diff + 2)
          : 60 * ((r - g) / diff + 4)
  return { h: (h + 360) % 360, s: max ? diff / max : 0, v: max }
}

const hex = computed(() => hsvZuHex(pk.h, pk.s, pk.v))
const hexFeld = ref('')

function melden() {
  hexFeld.value = hex.value
  emit('farbe', hex.value)
}

// Ziehen im Feld bzw. auf der Leiste (Zeiger bleibt «eingefangen», auch ausserhalb)
function ziehen(e, fn) {
  const el = e.currentTarget
  el.setPointerCapture(e.pointerId)
  const bewegen = ev => {
    const r = el.getBoundingClientRect()
    fn(
      Math.min(Math.max((ev.clientX - r.left) / r.width, 0), 1),
      Math.min(Math.max((ev.clientY - r.top) / r.height, 0), 1)
    )
    melden()
  }
  bewegen(e)
  el.onpointermove = bewegen
  el.onpointerup = () => {
    el.onpointermove = null
  }
}
const feldZiehen = e =>
  ziehen(e, (x, y) => {
    pk.s = x
    pk.v = 1 - y
  })
const leisteZiehen = e =>
  ziehen(e, x => {
    pk.h = x * 360
  })

function hexEingabe() {
  const h = hexZuHsv(hexFeld.value)
  if (h) {
    Object.assign(pk, h)
    emit('farbe', hex.value)
  }
}

async function pipette() {
  try {
    const r = await new window.EyeDropper().open() // Benutzer klickt irgendwo auf den Bildschirm
    Object.assign(pk, hexZuHsv(r.sRGBHex))
    melden()
  } catch {
    /* abgebrochen */
  }
}

function aussen(e) {
  if (box.value && !box.value.contains(e.target)) emit('schliessen')
}
onMounted(() => {
  Object.assign(pk, hexZuHsv(props.farbe) || {})
  hexFeld.value = hex.value
  setTimeout(() => document.addEventListener('click', aussen))
})
onUnmounted(() => document.removeEventListener('click', aussen))
</script>

<template>
  <div ref="box" class="picker open picker-text">
    <div class="sv" :style="{ '--hue': `hsl(${pk.h},100%,50%)` }" @pointerdown="feldZiehen">
      <div
        class="knob"
        :style="{ left: pk.s * 100 + '%', top: (1 - pk.v) * 100 + '%', background: hex }"
      ></div>
    </div>
    <div class="hue" @pointerdown="leisteZiehen">
      <div
        class="knob"
        :style="{ left: (pk.h / 360) * 100 + '%', background: `hsl(${pk.h},100%,50%)` }"
      ></div>
    </div>
    <div class="pick-row">
      <div class="prev" :style="{ background: hex }"></div>
      <input v-model="hexFeld" maxlength="7" @input="hexEingabe" />
      <button
        class="pipette"
        :disabled="!hatPipette"
        aria-label="Pipette: Farbe vom Bildschirm aufnehmen"
        title="Pipette: Farbe vom Bildschirm aufnehmen"
        @click="pipette"
      >
        <svg viewBox="0 0 24 24" fill="none" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <path d="m2 22 1-1h3l9-9" />
          <path d="M3 21v-3l9-9" />
          <path
            d="m15 6 3.4-3.4a2.1 2.1 0 1 1 3 3L18 9l.4.4a2.1 2.1 0 1 1-3 3l-3.8-3.8a2.1 2.1 0 1 1 3-3l.4.4Z"
          />
        </svg>
      </button>
    </div>
    <div class="pick-note">
      {{
        hatPipette
          ? 'Pipette funktioniert in Chrome und Edge.'
          : 'Pipette in diesem Browser nicht verfügbar (nur Chrome und Edge).'
      }}
    </div>
  </div>
</template>
