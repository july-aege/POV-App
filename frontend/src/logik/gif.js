// ============================================================================
//  gif.js  –  NEU: Animation (GIF) in der Vorschau abspielen
// ============================================================================
//
//  Zerlegt und umgerechnet wird das GIF im Backend (pov/gif/GifLeser.java und
//  GifService.java). Das Backend schickt ALLE Tabellen hintereinander zurück:
//    | Bild 0: N · n · 3 Bytes | Bild 1: N · n · 3 Bytes | …
//  und dazu die Anzeigedauer jedes Bildes (ms). Genau diese Bytes bekommt auch
//  die Firmware v3. Hier werden sie nur für die Vorschau nacheinander gezeigt,
//  im gleichen Takt wie auf dem Display.
//
//  GIF-Tempo (Einstellung «GIF-Geschwindigkeit»):
//    fps = 0  → Zeiten aus dem GIF
//    fps > 0  → jedes Bild 1000 / fps ms (Firmware: /set?bildms=…)
// ============================================================================

import { n } from './povMathe.js'

/** Schneidet Bild Nummer nr aus allen Tabellen heraus. */
export function bildAus(tabellen, bilder, nr) {
  const groesse = tabellen.length / bilder                    // Bytes pro Bild = N · n · 3
  return tabellen.subarray(nr * groesse, (nr + 1) * groesse)
}

/** Anzahl Stellungen N pro Bild (aus der Grösse). */
export function stellungen(tabellen, bilder) {
  return tabellen.length / bilder / (n * 3)
}

/** Durchschnittliche Bilder pro Sekunde aus den GIF-Zeiten (für das Einstellungsfeld). */
export function fpsAusMs(ms) {
  const mittel = ms.reduce((a, b) => a + b, 0) / ms.length
  return Math.max(1, Math.round(1000 / mittel))
}

/**
 * Spielt eine Animation ab: ruft zeigen(tabelleEinesBildes) jedes Mal auf, wenn das
 * nächste Bild dran ist.
 * @param anim    { tabellen: Uint8Array, bilder, ms: [..] }
 * @param fps     () => aktuelle Einstellung (0 = Zeiten aus dem GIF)
 * @param zeigen  Funktion, die ein Bild in die Vorschau zeichnet
 * @returns Funktion zum Anhalten
 */
export function abspielen(anim, fps, zeigen) {
  let nr = 0
  let timer = null
  const naechstes = () => {
    zeigen(bildAus(anim.tabellen, anim.bilder, nr))
    const f = fps()
    const dauer = f > 0 ? 1000 / f : anim.ms[nr]               // wie lange dieses Bild bleibt
    nr = (nr + 1) % anim.bilder
    timer = setTimeout(naechstes, dauer)
  }
  naechstes()
  return () => clearTimeout(timer)
}
