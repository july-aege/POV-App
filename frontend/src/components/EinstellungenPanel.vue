<script setup>
// Seitenfenster «Einstellungen» (Zahnrad): Bildlage, Anzeige, Test Ziel M2, Verbindung & Info.
// Jede Änderung wirkt sofort (Vorschau und ESP32), «Übernehmen» schliesst nur das Fenster.
import { computed } from 'vue'
import { zustand, STANDARD } from '../stores/zustand.js'
import { einstellen, aktualisieren } from '../services/anzeige.js'
import { N, n } from '../lib/povMathe.js'

const v3 = computed(() => zustand.status?.version === 'v3') // neue Firmware?

// ---- Bildlage ----
function versatzSetzen(w) {
  zustand.versatz = Math.min(360, Math.max(0, +w || 0))
  einstellen({ versatz: zustand.versatz })
}
function rueckwaertsUmschalten() {
  zustand.rueckwaerts = !zustand.rueckwaerts
  einstellen({ rueckwaerts: zustand.rueckwaerts ? 1 : 0 })
}
function spiegelnUmschalten() {
  // Spiegeln steckt in der Tabelle → neu rechnen und senden
  zustand.nichtSpiegeln = !zustand.nichtSpiegeln
  aktualisieren()
}

// ---- Anzeige ----
function korrekturUmschalten() {
  // Ziel M3 steckt in der Tabelle → neu rechnen und senden
  zustand.korrektur = !zustand.korrektur
  aktualisieren()
}
function fpsSetzen(w) {
  // 0 = Zeiten aus dem GIF
  zustand.fps = Math.max(0, Math.min(50, Math.round(+w || 0)))
  einstellen({ bildms: zustand.fps > 0 ? Math.round(1000 / zustand.fps) : 0 })
}

// ---- Test Ziel M2 ----
function modusSetzen(m) {
  zustand.modus = m
  einstellen({ modus: m })
}
function streifenSetzen(w) {
  const wert = Math.round(+w / 2) * 2 // gerade Zahl
  if (wert >= 2) {
    zustand.streifenN = wert
    einstellen({ n: wert })
  }
}
function taktSetzen(w) {
  const wert = Math.round(+w)
  if (wert >= 100 && wert <= 40000) {
    zustand.takt = wert
    einstellen({ takt: wert })
  }
}

// ---- alles auf Standard ----
function standard() {
  Object.assign(zustand, {
    versatz: STANDARD.versatz,
    rueckwaerts: STANDARD.rueckwaerts,
    hell: STANDARD.hell,
    fps: STANDARD.fps
  })
  einstellen(
    {
      versatz: STANDARD.versatz,
      rueckwaerts: STANDARD.rueckwaerts ? 1 : 0,
      hell: STANDARD.hell,
      ...(v3.value ? { bildms: 0 } : {})
    },
    'standard'
  )
  const neuRechnen =
    zustand.nichtSpiegeln !== STANDARD.nichtSpiegeln || zustand.korrektur !== STANDARD.korrektur
  zustand.nichtSpiegeln = STANDARD.nichtSpiegeln
  zustand.korrektur = STANDARD.korrektur
  if (neuRechnen) aktualisieren()
}
</script>

<template>
  <div class="overlay" @click="zustand.einstellungenOffen = false"></div>
  <aside class="drawer">
    <div class="drawer-head">
      <h2>⚙️ Einstellungen</h2>
      <button
        title="Schliessen"
        aria-label="Einstellungen schliessen"
        @click="zustand.einstellungenOffen = false"
      >
        ✕
      </button>
    </div>

    <div class="drawer-body">
      <div class="grp">
        <h3>Bildlage</h3>
        <div class="set">
          <div class="lbl">Hall-Versatz<small>Dreht das Bild, Standard 270°</small></div>
          <input
            class="num"
            type="number"
            :value="zustand.versatz"
            step="0.5"
            min="0"
            max="360"
            @change="versatzSetzen($event.target.value)"
          />
          °
        </div>
        <input
          type="range"
          min="0"
          max="360"
          step="0.5"
          :value="zustand.versatz"
          @input="versatzSetzen($event.target.value)"
        />
        <div class="quick">
          <button
            v-for="g in [0, 90, 180, 270]"
            :key="g"
            :class="{ on: zustand.versatz === g }"
            @click="versatzSetzen(g)"
          >
            {{ g }}°
          </button>
        </div>
        <div class="set">
          <div class="lbl">
            Nicht spiegeln<small>Bild und Text seitenrichtig anzeigen (Standard: an)</small>
          </div>
          <button
            class="tgl"
            :class="{ on: zustand.nichtSpiegeln }"
            :aria-pressed="String(zustand.nichtSpiegeln)"
            aria-label="Nicht spiegeln"
            @click="spiegelnUmschalten"
          ></button>
        </div>
        <div class="set">
          <div class="lbl">
            Drehrichtung umkehren<small
              >Passt die Anzeige an die Drehrichtung des Motors an (Standard: an). Ist das Bild auf dem
              Display gespiegelt, hier umschalten.</small
            >
          </div>
          <button
            class="tgl"
            :class="{ on: zustand.rueckwaerts }"
            :aria-pressed="String(zustand.rueckwaerts)"
            aria-label="Drehrichtung umkehren"
            @click="rueckwaertsUmschalten"
          ></button>
        </div>
      </div>

      <div class="grp">
        <h3>Anzeige</h3>
        <div class="set">
          <div class="lbl">
            Helligkeitskorrektur (Ziel M3)<small
              >Innere LEDs dunkler, damit das Bild gleichmässig wirkt</small
            >
          </div>
          <button
            class="tgl"
            :class="{ on: zustand.korrektur }"
            :aria-pressed="String(zustand.korrektur)"
            aria-label="Helligkeitskorrektur"
            @click="korrekturUmschalten"
          ></button>
        </div>
        <div class="set">
          <div class="lbl">
            GIF-Geschwindigkeit
            <small
              >Bilder pro Sekunde, 0 = wie im GIF{{
                zustand.fpsAusGif ? ` (dieses GIF: ca. ${zustand.fpsAusGif} fps)` : ''
              }}{{ v3 ? '' : ' · braucht Firmware v3' }}</small
            >
          </div>
          <input
            class="num"
            type="number"
            :value="zustand.fps"
            min="0"
            max="50"
            @change="fpsSetzen($event.target.value)"
          />
          fps
        </div>
      </div>

      <div class="grp">
        <h3>Test Ziel M2</h3>
        <div class="set">
          <div class="lbl">Modus</div>
          <div class="seg">
            <button
              v-for="m in ['bild', 'streifen', 'aus']"
              :key="m"
              :class="{ on: zustand.modus === m }"
              @click="modusSetzen(m)"
            >
              {{ m[0].toUpperCase() + m.slice(1) }}
            </button>
          </div>
        </div>
        <div class="set">
          <div class="lbl">Streifen N<small>Gerade Zahl</small></div>
          <input
            class="num"
            type="number"
            :value="zustand.streifenN"
            step="2"
            min="2"
            @change="streifenSetzen($event.target.value)"
          />
        </div>
        <div class="set">
          <div class="lbl">SPI-Takt</div>
          <input
            class="num"
            type="number"
            :value="zustand.takt"
            min="100"
            max="40000"
            @change="taktSetzen($event.target.value)"
          />
          kHz
        </div>
      </div>

      <div class="grp ohne-rand">
        <h3>Verbindung &amp; Info</h3>
        <div class="set">
          <div class="lbl">ESP32-Adresse</div>
          <span class="muted">192.168.4.1</span>
        </div>
        <div class="set">
          <div class="lbl">WLAN</div>
          <span class="muted">POV-Display</span>
        </div>
        <div class="set">
          <div class="lbl">Firmware</div>
          <span class="muted">{{
            zustand.status?.version || (zustand.verbunden ? 'v2 (ohne GIF)' : '–')
          }}</span>
        </div>
        <div class="set">
          <div class="lbl">Tabelle</div>
          <span class="muted">N = {{ N }} × {{ n }} LEDs × 3 Bytes</span>
        </div>
        <div class="set">
          <div class="lbl">Aktuelle Tabelle</div>
          <a class="btn" href="/api/tabelle">.bin herunterladen</a>
        </div>
      </div>
    </div>

    <div class="drawer-foot">
      <button class="btn" @click="standard">Auf Standard zurücksetzen</button>
      <button class="btn primary" @click="zustand.einstellungenOffen = false">Übernehmen</button>
    </div>
  </aside>
</template>
