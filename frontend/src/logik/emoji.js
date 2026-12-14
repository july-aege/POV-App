// ============================================================================
//  emoji.js  –  Emoji als Bild für das Display zeichnen
// ============================================================================
//
//  Emojis sehen je nach Betriebssystem anders aus (Windows, Mac, Android) und
//  liegen nicht genau in der Mitte ihres Schriftkastens. Darum:
//    1. Emoji gross auf eine Hilfsfläche zeichnen.
//    2. Die sichtbaren Pixel suchen (Durchsichtigkeit > 24 von 255).
//    3. Mitte der sichtbaren Form = Mitte des Displays (gleich viel Platz oben/unten,
//       links/rechts). Der am weitesten entfernte sichtbare Punkt kommt an den Rand.
//    4. Zoom: alles um den Faktor zoom/100 grösser oder kleiner.
//  Ergebnis: schwarze Fläche C × C (wird danach wie ein Bild behandelt).
// ============================================================================

import { C } from './povMathe.js'
import { neueFlaeche } from './platzierung.js'

const FUELLEN = 0.96          // bis 96 % des Radius
const HILFE = 400             // Grösse der Hilfsfläche in Pixeln
const SICHTBAR = 24           // ab dieser Deckkraft (0 bis 255) zählt ein Pixel als sichtbar

export function emojiZeichnen(emoji, zoom = 100) {
  // ---- 1. auf die Hilfsfläche zeichnen ----
  const hilfe = document.createElement('canvas')
  hilfe.width = hilfe.height = HILFE
  const hc = hilfe.getContext('2d', { willReadFrequently: true })
  hc.font = `${HILFE * 0.6}px "Segoe UI Emoji","Apple Color Emoji","Noto Color Emoji",sans-serif`
  hc.textAlign = 'center'
  hc.textBaseline = 'middle'
  hc.fillText(emoji, HILFE / 2, HILFE / 2)
  const px = hc.getImageData(0, 0, HILFE, HILFE).data

  // ---- 2. Rechteck um die sichtbaren Pixel ----
  let x1 = HILFE, y1 = HILFE, x2 = -1, y2 = -1
  for (let y = 0; y < HILFE; y++) {
    for (let x = 0; x < HILFE; x++) {
      if (px[(y * HILFE + x) * 4 + 3] > SICHTBAR) {
        if (x < x1) x1 = x
        if (x > x2) x2 = x
        if (y < y1) y1 = y
        if (y > y2) y2 = y
      }
    }
  }
  const flaeche = neueFlaeche()
  if (x2 < 0) return flaeche                         // nichts sichtbar (Emoji fehlt in der Schrift)

  // ---- 3. Mitte der Form und weitester Punkt davon ----
  const mx = (x1 + x2 + 1) / 2, my = (y1 + y2 + 1) / 2
  let rMax = 0
  for (let y = y1; y <= y2; y++) {
    for (let x = x1; x <= x2; x++) {
      if (px[(y * HILFE + x) * 4 + 3] > SICHTBAR) {
        // jeweils die von der Mitte weiter entfernte Pixelecke nehmen
        rMax = Math.max(rMax, Math.hypot(x + (x < mx ? 0 : 1) - mx, y + (y < my ? 0 : 1) - my))
      }
    }
  }

  // ---- 4. auf die Fläche C × C übertragen (Massstab k, mit Zoom) ----
  const k = (C / 2 * FUELLEN) / rMax * zoom / 100
  const ctx = flaeche.getContext('2d')
  ctx.imageSmoothingQuality = 'high'
  ctx.drawImage(hilfe, C / 2 - mx * k, C / 2 - my * k, HILFE * k, HILFE * k)
  return flaeche
}
