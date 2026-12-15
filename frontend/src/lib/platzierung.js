// ============================================================================
//  platzierung.js  –  Bild zuschneiden, spiegeln, zoomen, schieben (für die Sofort-Vorschau)
// ============================================================================
//
//  Gleiche Schritte wie im Backend:
//    BildVorbereitung.quadratZuschneiden  → quadratischAusschneiden()
//    BildVorbereitung.inKreisEinpassen    → inKreisEinpassen()   (GIFs)
//    Platzierung.platzieren               → platzieren()
//  Alles wird auf einer Zeichenfläche C × C gemacht (C = 4 · W, siehe povMathe.js).
//  Diese Fläche deckt den ganzen Bildkreis ab: C Pixel = 2R mm.
// ============================================================================

import { C, R, d } from './povMathe.js'

/** Neue, schwarze Zeichenfläche C × C. */
export function neueFlaeche() {
  const f = document.createElement('canvas')
  f.width = f.height = C
  const ctx = f.getContext('2d')
  ctx.fillStyle = '#000'
  ctx.fillRect(0, 0, C, C)
  return f
}

/**
 * Wie BildVorbereitung.quadratZuschneiden: aus der Mitte ein Quadrat (Seite = kürzere Seite),
 * durchsichtige Stellen werden schwarz. Ergebnis: Fläche C × C.
 * @param quelle  <img>, <canvas> oder ImageBitmap
 */
export function quadratischAusschneiden(quelle) {
  const breite = quelle.naturalWidth || quelle.width
  const hoehe = quelle.naturalHeight || quelle.height
  const a = Math.min(breite, hoehe)                     // Seite a = min(B, H)
  const xStart = (breite - a) / 2                       // x_Start = (B − a) / 2
  const yStart = (hoehe - a) / 2                        // y_Start = (H − a) / 2
  const f = neueFlaeche()                               // schwarz = Transparenz wird Schwarz
  const ctx = f.getContext('2d')
  ctx.imageSmoothingQuality = 'high'
  ctx.drawImage(quelle, xStart, yStart, a, a, 0, 0, C, C)
  return f
}

/**
 * Wie BildVorbereitung.inKreisEinpassen (für GIFs): das ganze Bild in die Mitte, so klein,
 * dass es mit allen vier Ecken in den Bildkreis passt (Diagonale = C). Rest schwarz.
 * @param quelle  <img>, <canvas> oder ImageBitmap
 */
export function inKreisEinpassen(quelle) {
  const breite = quelle.naturalWidth || quelle.width
  const hoehe = quelle.naturalHeight || quelle.height
  const a = Math.ceil(Math.sqrt(breite * breite + hoehe * hoehe))   // Seite a = √(B² + H²)
  const s = C / a                                                   // Massstab auf die Fläche C × C
  const f = neueFlaeche()
  const ctx = f.getContext('2d')
  ctx.imageSmoothingQuality = 'high'
  ctx.drawImage(quelle, (a - breite) / 2 * s, (a - hoehe) / 2 * s, breite * s, hoehe * s)
  return f
}

/**
 * Wie Platzierung.platzieren (Backend): zuerst spiegeln, dann zoomen und schieben.
 * @param quadrat  Fläche C × C
 * @param lage     { posX, posY (LEDs, + = rechts/oben), zoom (%), spiegeln (true/false) }
 */
export function platzieren(quadrat, lage) {
  if (!lage.posX && !lage.posY && lage.zoom === 100 && !lage.spiegeln) return quadrat   // nichts zu tun
  const p = C / (2 * R)                                 // Pixel pro mm:  p = C / (2R)
  const dx = lage.posX * d * p                          // dx = posX · d · p
  const dy = -lage.posY * d * p                         // dy = −posY · d · p (y zeigt nach unten)
  const z = lage.zoom / 100

  const f = neueFlaeche()
  const ctx = f.getContext('2d')
  ctx.imageSmoothingQuality = 'high'
  ctx.translate(C / 2 + dx, C / 2 + dy)                 // 3. zurück in die Mitte + verschieben
  ctx.scale(lage.spiegeln ? -z : z, z)                  // 2. zoomen (und bei Bedarf spiegeln)
  ctx.translate(-C / 2, -C / 2)                         // 1. Bildmitte in den Ursprung
  ctx.drawImage(quadrat, 0, 0)
  return f
}
