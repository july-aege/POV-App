// ============================================================================
//  povMathe.js  –  die Rechnung aus pov/mathe (Java) als JavaScript
// ============================================================================
//
//  Wozu?
//  Damit die Vorschau sofort reagiert (z. B. beim Ziehen am Positions-Regler),
//  rechnet das Frontend die Tabelle selbst aus, GENAU mit denselben Formeln wie
//  das Backend. Sobald die Antwort vom Backend da ist, zeigt die Vorschau die
//  Tabelle des Backends (= die Bytes, die der ESP32 bekommt).
//
//  WICHTIG: Hier wird nichts neu hergeleitet. Jede Funktion ist eine 1:1-Übersetzung
//  der Java-Datei, die im Kommentar steht. Ändert man dort etwas (z. B. r0),
//  muss man es hier gleich ändern.
// ============================================================================

// ---- Grundwerte.java (Schritt 0) ---------------------------------------------
export const n = 21                                   // Anzahl LEDs pro Arm
export const d = 7.0                                  // Abstand LED-Mitte zu LED-Mitte in mm
export const r0 = 20.0                                // Achse bis innerste LED in mm (PLATZHALTER, wie Java)
export const rMax = r0 + (n - 1) * d                  // r_max = r0 + (n − 1) · d
export const R = rMax + d / 2                         // R = r_max + d/2
export const N = 2 * Math.ceil((2 * Math.PI * rMax / d) / 2)   // N ≈ 2π · r_max / d, gerade aufgerundet
export const deltaTheta = 360.0 / N                   // Δθ = 360° / N
export const W = 2 * Math.round((2 * (2 * R / d)) / 2)          // W = 2 · 2R / d, gerade gerundet
export const s = W / (2 * R)                          // s = W / (2R)  (Pixel pro mm)

// Grösse der Zeichenfläche im Frontend: genau 4 · W, damit beim Verkleinern
// auf W × W immer 4 × 4 Pixel zu einem werden (gleiches Flächenmittel wie Java).
export const C = 4 * W

// ---- Umrechnung.java (Schritte 1 bis 3) ----------------------------------------
export const theta = k => k * deltaTheta                                  // θ_k = k · Δθ
export const radius = i => r0 + i * d                                     // r_i = r0 + i · d
const bogen = grad => grad * Math.PI / 180                                // Grad → Bogenmass
export const x = (r, thetaGrad) => r * Math.cos(bogen(thetaGrad))         // x = r · cos θ
export const y = (r, thetaGrad) => r * Math.sin(bogen(thetaGrad))         // y = r · sin θ
export const u = xx => W / 2.0 + xx * s                                   // u = W/2 + x · s
export const v = yy => W / 2.0 - yy * s                                   // v = W/2 − y · s

// ---- Farbe.java (Schritte 4 bis 6) ----------------------------------------------
// bild = { breite, daten } mit daten = Uint8ClampedArray (R, G, B, A pro Pixel)
function pixel(bild, spalte, zeile) {
  spalte = Math.min(Math.max(spalte, 0), bild.breite - 1)   // Rand: nächstes Pixel im Bild nehmen
  zeile = Math.min(Math.max(zeile, 0), bild.breite - 1)
  const j = (zeile * bild.breite + spalte) * 4
  return [bild.daten[j], bild.daten[j + 1], bild.daten[j + 2]]
}

export function ledFarbe(bild, uu, vv) {
  const u0 = Math.floor(uu - 0.5)              // Schritt 4a: u0 = abrunden(u − 0.5)
  const v0 = Math.floor(vv - 0.5)              //             v0 = abrunden(v − 0.5)
  const a = uu - (u0 + 0.5)                    // Schritt 4b: a = u − (u0 + 0.5)
  const b = vv - (v0 + 0.5)                    //             b = v − (v0 + 0.5)
  const w00 = (1 - a) * (1 - b)                // Schritt 5: Anteile der 4 Pixel
  const w10 = a * (1 - b)
  const w01 = (1 - a) * b
  const w11 = a * b
  const p00 = pixel(bild, u0, v0), p10 = pixel(bild, u0 + 1, v0)
  const p01 = pixel(bild, u0, v0 + 1), p11 = pixel(bild, u0 + 1, v0 + 1)
  const farbe = [0, 0, 0]
  for (let kanal = 0; kanal < 3; kanal++) {    // Schritt 6: gewichteter Durchschnitt, gerundet
    farbe[kanal] = Math.round(w00 * p00[kanal] + w10 * p10[kanal] + w01 * p01[kanal] + w11 * p11[kanal])
  }
  return farbe
}

// ---- Helligkeit.java (Ziel M3) ----------------------------------------------------
export const faktor = i => radius(i) / rMax    // f_i = r_i / r_max

// ---- Tabelle.java ---------------------------------------------------------------------
// Ergebnis direkt als Byte-Reihe (gleicher Aufbau wie Tabelle.bytes): Index = (k · n + i) · 3
export function tabelleBerechnen(bildKlein, korrektur) {
  const daten = new Uint8Array(N * n * 3)
  for (let k = 0; k < N; k++) {                          // jede Stellung k
    for (let i = 0; i < n; i++) {                        // jede LED i
      const t = theta(k), r = radius(i)                  // Schritt 1
      const c = ledFarbe(bildKlein, u(x(r, t)), v(y(r, t)))   // Schritte 2 bis 6
      const f = korrektur ? faktor(i) : 1                // Ziel M3 (Helligkeit.korrigieren)
      const index = (k * n + i) * 3
      daten[index] = Math.round(c[0] * f)
      daten[index + 1] = Math.round(c[1] * f)
      daten[index + 2] = Math.round(c[2] * f)
    }
  }
  return daten
}

// ---- BildVorbereitung.verkleinern (Flächenmittel) -----------------------------------
// Die Zeichenfläche ist C × C = 4W × 4W: jedes kleine Pixel = Mittelwert von 4 × 4 grossen.
export function verkleinern(leinwand) {
  const gross = leinwand.getContext('2d').getImageData(0, 0, C, C).data
  const f = C / W                                        // = 4
  const daten = new Uint8ClampedArray(W * W * 4)
  for (let zeile = 0; zeile < W; zeile++) {
    for (let spalte = 0; spalte < W; spalte++) {
      let r = 0, g = 0, b = 0
      for (let dy = 0; dy < f; dy++) {
        for (let dx = 0; dx < f; dx++) {
          const j = ((zeile * f + dy) * C + (spalte * f + dx)) * 4
          r += gross[j]; g += gross[j + 1]; b += gross[j + 2]
        }
      }
      const j = (zeile * W + spalte) * 4
      daten[j] = r / (f * f); daten[j + 1] = g / (f * f); daten[j + 2] = b / (f * f); daten[j + 3] = 255
    }
  }
  return { breite: W, daten }
}

// ---- Hilfe: Base64 (vom Backend) → Bytes -------------------------------------------------
export function ausBase64(text) {
  const roh = atob(text)
  const bytes = new Uint8Array(roh.length)
  for (let j = 0; j < roh.length; j++) bytes[j] = roh.charCodeAt(j)
  return bytes
}
