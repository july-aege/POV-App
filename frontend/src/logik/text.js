// ============================================================================
//  text.js  –  NEU: Text für das Display zeichnen (eigene Logik, getrennt vom Rest)
// ============================================================================
//
//  Ablauf:
//    1. umbrechen():  Text in Zeilen aufteilen (Wörter zusammenhalten, zu lange
//                     Wörter gleichmässig teilen: MATTEO → MAT / TEO).
//    2. Alle möglichen Umbrüche (1, 2 oder 3 Zeilen) durchrechnen und für jeden
//       die grösste Schrift suchen, bei der alles im Kreis liegt.
//    3. Bei Zoom 100 % gewinnt die grösste Schrift (am besten lesbar). Beim Zoomen
//       wird die Schrift grösser/kleiner, und es gewinnt der Umbruch mit den
//       WENIGSTEN Zeilen, der in dieser Grösse noch ganz ins Display passt
//       (rausgezoomt: MATTEO auf einer Zeile).
//    4. Zeichnen: jede Zeile waagerecht in der Mitte, der ganze Block senkrecht in
//       der Mitte. Gemessen wird die sichtbare Tinte der Buchstaben, nicht der
//       Schriftkasten (sonst sitzt der Text zu hoch).
//  Bei 2 Zeilen bleibt zwischen den Zeilen mindestens das Mittelloch frei
//  (dort gibt es keine LEDs).
//
//  Ergebnis ist eine schwarze Zeichenfläche C × C mit dem Text. Sie wird danach
//  wie ein Bild behandelt (Tabelle rechnen bzw. als PNG ans Backend).
// ============================================================================

import { C, R, r0, d } from './povMathe.js'
import { neueFlaeche } from './platzierung.js'

export const MAX_ZEICHEN = 15           // Richtwert: 3 Zeilen × 5 Zeichen sind mit 21 LEDs pro Arm lesbar
export const MAX_PRO_ZEILE = 5
export const MAX_ZEILEN = 3

const FUELLEN = 0.96                    // bis 96 % des Radius füllen (etwas Rand)
const SCHRIFT = '900 {px}px Consolas, "Courier New", monospace'   // fette Schrift mit gleich breiten Zeichen
const ABSTAND = 0.08                    // Abstand zwischen Buchstaben (Anteil der Schriftgrösse)

/** Schritt 1: Text in Zeilen mit höchstens proZeile Zeichen teilen. */
export function umbrechen(text, proZeile = MAX_PRO_ZEILE) {
  const zeilen = []
  let zeile = ''
  for (let wort of text.trim().split(/\s+/).filter(Boolean)) {
    if (wort.length > proZeile) {
      // zu langes Wort gleichmässig teilen (MATTEO → MAT / TEO statt MATTE / O)
      if (zeile) { zeilen.push(zeile); zeile = '' }
      const teile = Math.ceil(wort.length / proZeile)
      const laenge = Math.ceil(wort.length / teile)
      while (wort.length > laenge) { zeilen.push(wort.slice(0, laenge)); wort = wort.slice(laenge) }
    }
    if (!zeile) zeile = wort                                            // erstes Wort der Zeile
    else if ((zeile + ' ' + wort).length <= proZeile) zeile += ' ' + wort   // passt noch dazu
    else { zeilen.push(zeile); zeile = wort }                           // neue Zeile
  }
  if (zeile) zeilen.push(zeile)
  return zeilen
}

/** Misst eine Zeile: sichtbare Breite und Höhe der Tinte (nicht der Schriftkasten). */
function zeileMessen(ctx, zeile, px) {
  const abst = px * ABSTAND
  let x = 0, auf = 0, ab = 0, links = Infinity, rechts = -Infinity
  for (const zeichen of zeile) {
    const m = ctx.measureText(zeichen)
    if (zeichen !== ' ') {
      auf = Math.max(auf, m.actualBoundingBoxAscent)                   // über der Grundlinie
      ab = Math.max(ab, m.actualBoundingBoxDescent)                    // unter der Grundlinie
      links = Math.min(links, x - m.actualBoundingBoxLeft)
      rechts = Math.max(rechts, x + m.actualBoundingBoxRight)
    }
    x += m.width + abst
  }
  return { breite: rechts - links, links, auf, ab, abst }
}

/** Lage aller Zeilen bei Schriftgrösse px (Mittelpunkt des Blocks = 0). */
function anordnen(ctx, zeilen, px) {
  const loch = C * (2 * (r0 - d / 2)) / (2 * R)                        // Durchmesser des Mittellochs in Pixeln
  ctx.font = SCHRIFT.replace('{px}', px)
  const z = zeilen.map(t => ({ t, ...zeileMessen(ctx, t, px) }))
  const hoehe = Math.max(...z.map(l => l.auf + l.ab))                  // alle Zeilen gleich hoch
  const luecke = z.length === 2 ? Math.max(hoehe * 0.3, loch * 1.1) : hoehe * 0.3
  const gesamt = z.length * hoehe + (z.length - 1) * luecke
  let oben = -gesamt / 2
  for (const l of z) { l.oben = oben; l.hoehe = hoehe; oben += hoehe + luecke }
  return z
}

/** Grösste Schrift, bei der alle 4 Ecken jeder Zeile im Kreis liegen (Halbierungsverfahren). */
function groessteSchrift(ctx, zeilen) {
  const rand = C / 2 * FUELLEN
  const passt = px => anordnen(ctx, zeilen, px).every(l => {
    const x = l.breite / 2
    return [[-x, l.oben], [x, l.oben], [-x, l.oben + l.hoehe], [x, l.oben + l.hoehe]]
      .every(([a, b]) => Math.hypot(a, b) <= rand)
  })
  let klein = 2, gross = C
  for (let schritt = 0; schritt < 22; schritt++) {
    const mitte = (klein + gross) / 2
    if (passt(mitte)) klein = mitte; else gross = mitte
  }
  return klein
}

/**
 * Zeichnet den Text auf eine neue Fläche C × C.
 * @param text   Text (wird in Grossbuchstaben gezeichnet)
 * @param farbe  z. B. '#ffe66b'
 * @param zoom   Zoom in % (100 = so gross wie möglich)
 * @returns { flaeche, zeilen }  zeilen = gewählter Umbruch (für die Anzeige «Grösse»)
 */
export function textZeichnen(text, farbe, zoom = 100) {
  const flaeche = neueFlaeche()
  const ctx = flaeche.getContext('2d')
  text = text.toUpperCase().trim()
  if (!text) return { flaeche, zeilen: [] }

  // Schritt 2: alle Umbrüche mit höchstens MAX_ZEILEN Zeilen.
  // Wörter, die in eine Zeile passen (höchstens MAX_PRO_ZEILE Zeichen), werden nie getrennt:
  // darum nur bis zur Länge des längsten Wortes (höchstens MAX_PRO_ZEILE) hinunter probieren.
  const laengstesWort = Math.max(...text.split(/\s+/).map(w => w.length))
  const minProZeile = Math.min(laengstesWort, MAX_PRO_ZEILE)
  const varianten = [], gesehen = new Set()
  for (let proZeile = text.length; proZeile >= minProZeile; proZeile--) {
    const zeilen = umbrechen(text, proZeile)
    const schluessel = zeilen.join('|')
    if (zeilen.length > MAX_ZEILEN || gesehen.has(schluessel)) continue
    gesehen.add(schluessel)
    varianten.push({ zeilen, max: groessteSchrift(ctx, zeilen) })
  }
  if (!varianten.length) varianten.push({ zeilen: umbrechen(text).slice(0, MAX_ZEILEN), max: 4 })

  // Schritt 3: Zoom anwenden und passenden Umbruch wählen
  const beste = varianten.reduce((a, b) => (b.max > a.max ? b : a))
  const px = beste.max * zoom / 100
  const gewaehlt = varianten
    .filter(vari => vari.max >= px - 0.01)                               // passt in dieser Grösse
    .sort((a, b) => a.zeilen.length - b.zeilen.length || b.max - a.max)[0] || beste

  // Schritt 4: zeichnen (Grundlinie so, dass die Tinte senkrecht in der Mitte liegt)
  const z = anordnen(ctx, gewaehlt.zeilen, px)
  ctx.fillStyle = farbe
  for (const l of z) {
    let x = C / 2 - l.breite / 2 - l.links
    const grund = C / 2 + l.oben + l.auf + (l.hoehe - l.auf - l.ab) / 2
    for (const zeichen of l.t) {
      ctx.fillText(zeichen, x, grund)
      x += ctx.measureText(zeichen).width + l.abst
    }
  }
  return { flaeche, zeilen: gewaehlt.zeilen }
}
