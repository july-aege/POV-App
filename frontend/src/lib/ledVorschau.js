// ============================================================================
//  ledVorschau.js  –  1:1-Vorschau: zeichnet die Tabelle so, wie sie das Display zeigt
// ============================================================================
//
//  Grundlage ist Simulator.java (Tabelle zurück in ein Bild): Für jedes Pixel der
//  Vorschau wird bestimmt, welche LED i bei welcher Stellung k dort leuchtet, und
//  dessen Farbe aus der Tabelle genommen. Dazu kommt, was die Firmware beim Anzeigen
//  noch macht:
//    - Helligkeit:  Farbe · hell / 100   (fuellen() in der Firmware, ganzzahlig)
//    - Hall-Versatz und Drehrichtung: welche Tabellenzeile an welcher Stelle erscheint
//      (Annahme: bei 270° ist das Bild gerade, so wie es die App als Standard setzt)
//    - Modus «streifen» (Ziel M2) und «aus», Lichter aus
//    - seitenverkehrt: Das echte Display zeigt die Tabelle seitenverkehrt (Motor dreht
//      andersherum als in der Rechnung, siehe DISPLAY_SEITENVERKEHRT in zustand.js).
//      Die Vorschau zeichnet darum ebenfalls seitenverkehrt (x → −x).
//  In der Mitte (innerhalb r0 − d/2) und ausserhalb R gibt es keine LED: schwarz.
// ============================================================================

import { n, d, r0, R, N as N_STANDARD } from './povMathe.js'

// Zuordnung Pixel → (k, i) wird nur neu gerechnet, wenn sich Grösse oder N ändert (schneller).
let karte = null   // { groesse, N, seitenverkehrt, k: Int16Array, i: Int8Array }

function karteRechnen(groesse, N, seitenverkehrt) {
  const k = new Int16Array(groesse * groesse)
  const i = new Int8Array(groesse * groesse)
  const sG = groesse / (2 * R)               // Pixel pro mm der Vorschau
  const mitte = groesse / 2
  const dTheta = 360 / N
  for (let zeile = 0; zeile < groesse; zeile++) {
    for (let spalte = 0; spalte < groesse; spalte++) {
      let x = (spalte + 0.5 - mitte) / sG              // Pixel → mm (Schritt 3 rückwärts)
      if (seitenverkehrt) x = -x                       // wie das echte Display (siehe oben)
      const y = (mitte - (zeile + 0.5)) / sG
      const r = Math.sqrt(x * x + y * y)               // r = √(x² + y²)
      let th = Math.atan2(y, x) * 180 / Math.PI        // Winkel in Grad
      if (th < 0) th += 360
      const j = zeile * groesse + spalte
      i[j] = Math.round((r - r0) / d)                  // i = runden((r − r0) / d)
      k[j] = Math.round(th / dTheta) % N               // k = runden(θ / Δθ) mod N
    }
  }
  return { groesse, N, seitenverkehrt, k, i }
}

/**
 * Zeichnet auf die Leinwand.
 * @param leinwand  <canvas>, quadratisch
 * @param tabelle   Uint8Array (N · n · 3 Bytes) oder null
 * @param e         Einstellungen: { hell, versatz, rueckwaerts, licht, modus, streifenN, seitenverkehrt }
 */
export function zeichnen(leinwand, tabelle, e) {
  const groesse = leinwand.width
  const streifen = e.modus === 'streifen'
  const N = streifen ? e.streifenN : (tabelle ? tabelle.length / (n * 3) : N_STANDARD)
  const sv = !!e.seitenverkehrt
  if (!karte || karte.groesse !== groesse || karte.N !== N || karte.seitenverkehrt !== sv) {
    karte = karteRechnen(groesse, N, sv)
  }

  const ctx = leinwand.getContext('2d')
  const bild = ctx.createImageData(groesse, groesse)
  const px = bild.data

  // Versatz in Stellungen wie in der Firmware: v = runden(Versatz / 360 · N), bezogen auf 270°
  const verschiebung = Math.round((e.versatz - 270) / 360 * N)
  const aus = !e.licht || e.modus === 'aus' || (!streifen && !tabelle)

  for (let j = 0; j < karte.k.length; j++) {
    const i = karte.i[j]
    px[j * 4 + 3] = 255                                 // undurchsichtig (schwarz = LED aus)
    if (aus || i < 0 || i >= n) continue                // keine LED oder alles aus
    let k = karte.k[j]
    if (e.rueckwaerts) k = (N - k) % N                  // Drehrichtung umkehren (wie Firmware)
    k = ((k + verschiebung) % N + N) % N                // Hall-Versatz (wie Firmware)

    let r, g, b
    if (streifen) {                                     // Ziel M2: gerade Stellung weiss (64), ungerade aus
      r = g = b = (k % 2 === 0) ? 64 : 0
    } else {
      const t = (k * n + i) * 3
      r = Math.floor(tabelle[t] * e.hell / 100)         // Helligkeit wie fuellen(): c · hell / 100
      g = Math.floor(tabelle[t + 1] * e.hell / 100)
      b = Math.floor(tabelle[t + 2] * e.hell / 100)
    }
    px[j * 4] = r; px[j * 4 + 1] = g; px[j * 4 + 2] = b
  }
  ctx.putImageData(bild, 0, 0)
}
