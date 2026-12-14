// ============================================================================
//  povMathe.test.js  –  rechnet das Frontend dieselben Tabellen wie das Backend?
// ============================================================================
//
//  Prüft tabelleBerechnen() aus src/lib/povMathe.js (Schritte 1 bis 6 und Ziel M3)
//  Byte für Byte gegen die .bin-Dateien von Java:
//    - Eingabe: das von Java verkleinerte Bild backend/ausgabe/<name>_klein.png (W × W).
//      So wird genau die Rechnung verglichen, nicht das Verkleinern (Browser und Java
//      verkleinern verschieden, siehe README.md, Hinweise).
//    - ohne Korrektur  ==  backend/ausgabe/<name>_tabelle_ohne.bin
//    - mit Korrektur   ==  backend/ausgabe/<name>_tabelle.bin
//    - ohne Korrektur  ==  Archiv: 08_Code/Archiv/POV-App/backend/ausgabe/<name>_tabelle.bin
//                          (erstellt vor der Helligkeitskorrektur, also ohne Korrektur;
//                          wird übersprungen, wenn der Archiv-Ordner fehlt, z. B. im GitHub-Repo)
//
//  Vorher einmal im Ordner backend:  mvn test   (erzeugt backend/ausgabe)
//  Dann im Ordner frontend:          npm test
// ============================================================================

import { describe, it, expect } from 'vitest'
import { existsSync, readdirSync, readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { join } from 'node:path'
import { PNG } from 'pngjs'
import { tabelleBerechnen, N, n, W } from '../src/lib/povMathe.js'

const AUSGABE = fileURLToPath(new URL('../../backend/ausgabe/', import.meta.url))
const ARCHIV = fileURLToPath(new URL('../../../Archiv/POV-App/backend/ausgabe/', import.meta.url))

const namen = existsSync(AUSGABE)
  ? readdirSync(AUSGABE).filter(d => d.endsWith('_klein.png')).map(d => d.replace('_klein.png', '')).sort()
  : []

/** Liest ein PNG als { breite, daten } (RGBA), so wie povMathe.js Bilder erwartet. */
function bildLesen(datei) {
  const png = PNG.sync.read(readFileSync(datei))
  return { breite: png.width, hoehe: png.height, daten: new Uint8ClampedArray(png.data) }
}

/** Vergleicht Byte für Byte; bei einem Unterschied steht in der Meldung, wo (Stellung k, LED i, Farbe). */
function gleicheBytes(js, bin, was) {
  expect(js.length, `${was}: Länge`).toBe(bin.length)
  const j = js.findIndex((b, x) => b !== bin[x])
  if (j >= 0) {
    const k = Math.floor(j / 3 / n), i = Math.floor(j / 3) % n, farbe = 'RGB'[j % 3]
    expect.fail(`${was}: erster Unterschied bei Byte ${j} (k = ${k}, i = ${i}, ${farbe}): JS ${js[j]}, Java ${bin[j]}`)
  }
}

describe('povMathe.js rechnet wie Java (Tabelle.java, Helligkeit.java)', () => {
  it('Ausgabe von «mvn test» ist vorhanden', () => {
    expect(namen.length, `Keine Bilder in ${AUSGABE}. Zuerst im Ordner backend «mvn test» ausführen.`)
      .toBeGreaterThan(0)
  })

  for (const name of namen) {
    describe(name, () => {
      const bild = bildLesen(join(AUSGABE, `${name}_klein.png`))

      it(`Bild ist W × W = ${W} × ${W}`, () => {
        expect([bild.breite, bild.hoehe]).toEqual([W, W])
      })

      it('ohne Korrektur = _tabelle_ohne.bin', () => {
        gleicheBytes(tabelleBerechnen(bild, false), readFileSync(join(AUSGABE, `${name}_tabelle_ohne.bin`)), name)
      })

      it('mit Korrektur (Ziel M3) = _tabelle.bin', () => {
        const js = tabelleBerechnen(bild, true)
        expect(js.length).toBe(N * n * 3)
        gleicheBytes(js, readFileSync(join(AUSGABE, `${name}_tabelle.bin`)), name)
      })

      const archivDatei = join(ARCHIV, `${name}_tabelle.bin`)
      it.skipIf(!existsSync(archivDatei))('ohne Korrektur = Archiv-Tabelle (POV-App im Archiv)', () => {
        gleicheBytes(tabelleBerechnen(bild, false), readFileSync(archivDatei), `${name} (Archiv)`)
      })
    })
  }
})
