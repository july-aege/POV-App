// ============================================================================
//  anzeige.js  –  Inhalt → Vorschau → Backend → ESP32
// ============================================================================
//
//  Jedes Mal, wenn sich der Inhalt oder seine Lage ändert:
//    1. SOFORT im Browser rechnen (povMathe.js, gleiche Formeln wie Java) und die
//       Vorschau zeichnen → reagiert ohne Wartezeit, z. B. beim Ziehen am Regler.
//    2. Nach 0,3 s Ruhe an das Backend schicken (POST /api/anzeigen). Das Backend
//       rechnet die Tabelle(n), schickt sie an den ESP32 und gibt sie zurück.
//    3. Die Vorschau zeigt danach die Tabelle des Backends = genau die Bytes auf
//       dem Display (bei GIFs alle Bilder nacheinander).
//
//  Was wohin geht:
//    Text / Emoji  zeichnet das Frontend (text.js, emoji.js) inkl. Zoom, weil der
//                  Zoom den Zeilenumbruch ändert. Ans Backend geht das PNG ohne
//                  Verschiebung; Verschieben und Spiegeln macht das Backend.
//    Bild / GIF    gehen als Originaldatei ans Backend, dazu Position, Zoom, Spiegeln.
//                  Bilder werden quadratisch zugeschnitten, GIFs ganz in den Kreis eingepasst.
// ============================================================================

import { zustand, vorschauTabelle, STANDARD } from '../stores/zustand.js'
import { postForm, postJson, getJson } from './api.js'
import { verkleinern, tabelleBerechnen, ausBase64 } from '../lib/povMathe.js'
import { quadratischAusschneiden, inKreisEinpassen, platzieren } from '../lib/platzierung.js'
import { textZeichnen } from '../lib/text.js'
import { emojiZeichnen } from '../lib/emoji.js'
import { abspielen, fpsAusMs } from '../lib/gif.js'

const WARTEN_MS = 300           // so lange nach der letzten Änderung warten, dann senden
let sendeTimer = null
let anfrageNr = 0               // nur die Antwort der neuesten Anfrage zählt
let animationStoppen = null     // Funktion, die die laufende GIF-Vorschau anhält
let bildCache = { url: null, bild: null }   // geladenes <img> des aktuellen Bildes/GIFs

// ---- Hilfen -------------------------------------------------------------------------

/** Lädt ein Bild aus einer Adresse (z. B. blob:…) und wartet, bis es da ist. */
function bildLaden(url) {
  if (bildCache.url === url) return Promise.resolve(bildCache.bild)
  return new Promise((ok, fehler) => {
    const bild = new Image()
    bild.onload = () => { bildCache = { url, bild }; ok(bild) }
    bild.onerror = () => fehler(new Error('Bild konnte nicht gelesen werden.'))
    bild.src = url
  })
}

function animationAnhalten() {
  if (animationStoppen) { animationStoppen(); animationStoppen = null }
}

/** Zeichnet den aktuellen Inhalt (noch ohne Verschiebung) auf eine Fläche C × C. */
async function inhaltZeichnen() {
  const i = zustand.inhalt
  if (i.art === 'text') {
    const t = textZeichnen(i.text, zustand.textFarbe, zustand.lage.zoom)
    zustand.textZeilen = t.zeilen
    return t.flaeche
  }
  if (i.art === 'emoji') return emojiZeichnen(i.emoji, zustand.lage.zoom)
  const bild = await bildLaden(i.datei.url)
  if (i.art === 'gif') return inKreisEinpassen(bild)                  // GIF (erstes Bild): ganz im Kreis
  return quadratischAusschneiden(bild)                                // Bild: Mitte quadratisch
}

/** Position, Zoom und Spiegeln, wie sie auf die Fläche angewendet werden. */
function lage() {
  const textOderEmoji = zustand.inhalt.art === 'text' || zustand.inhalt.art === 'emoji'
  return {
    posX: zustand.lage.posX,
    posY: zustand.lage.posY,
    zoom: textOderEmoji ? 100 : zustand.lage.zoom,   // Text/Emoji: Zoom schon beim Zeichnen
    spiegeln: !zustand.nichtSpiegeln
  }
}

// ---- 1. sofort im Browser ---------------------------------------------------------------

async function sofortVorschau() {
  const flaeche = platzieren(await inhaltZeichnen(), lage())
  const tabelle = tabelleBerechnen(verkleinern(flaeche), zustand.korrektur)
  animationAnhalten()                    // bei GIFs bis zur Antwort nur das erste Bild
  vorschauTabelle.value = tabelle
}

// ---- 2. und 3. Backend und ESP32 -------------------------------------------------------------

async function backendSenden(senden) {
  const nr = ++anfrageNr
  const i = zustand.inhalt
  const l = lage()
  const form = new FormData()

  if (i.art === 'text' || i.art === 'emoji') {
    const flaeche = await inhaltZeichnen()                                   // ohne Verschiebung
    const png = await new Promise(ok => flaeche.toBlob(ok, 'image/png'))
    form.append('datei', png, i.art + '.png')
  } else {
    form.append('datei', i.datei.datei, i.datei.name)                        // Originaldatei
  }
  form.append('korrektur', zustand.korrektur)
  form.append('posX', l.posX)
  form.append('posY', l.posY)
  form.append('zoom', l.zoom)
  form.append('spiegeln', l.spiegeln)
  form.append('senden', senden)

  zustand.laeuft = true
  try {
    const antwort = await postForm('/api/anzeigen', form)
    if (nr !== anfrageNr) return                       // inzwischen gibt es eine neuere Anfrage
    const a = antwort.anzeige
    const tabellen = ausBase64(a.tabelle)
    animationAnhalten()
    if (a.bilder > 1) {                                // GIF: alle Bilder abspielen
      if (!zustand.fps) zustand.fpsAusGif = fpsAusMs(a.ms)
      animationStoppen = abspielen({ tabellen, bilder: a.bilder, ms: a.ms },
        () => zustand.fps, t => { vorschauTabelle.value = t })
    } else {
      vorschauTabelle.value = tabellen
    }
    if (antwort.esp) { zustand.status = antwort.esp; zustand.verbunden = true; zustand.meldung = '' }
    if (antwort.fehler_esp) zustand.meldung = antwort.fehler_esp
  } catch (e) {
    if (nr === anfrageNr) zustand.meldung = e.message
  } finally {
    if (nr === anfrageNr) zustand.laeuft = false
  }
}

/**
 * Inhalt oder Lage hat sich geändert: Vorschau sofort, Display nach kurzer Ruhe.
 * @param senden  false = nur Vorschau (z. B. beim Start der Seite)
 */
export async function aktualisieren(senden = true) {
  try {
    await sofortVorschau()
  } catch (e) {
    zustand.meldung = e.message
    return
  }
  clearTimeout(sendeTimer)
  sendeTimer = setTimeout(() => backendSenden(senden), WARTEN_MS)
}

/** Neuer Inhalt: Position und Zoom zurück auf Mitte / 100 %, dann anzeigen. */
export function inhaltSetzen(neu) {
  zustand.inhalt = { art: 'text', text: '', emoji: '', datei: null, name: '', ...neu }
  zustand.lage = { posX: 0, posY: 0, zoom: 100 }
  zustand.fpsAusGif = 0
  aktualisieren()
}

// ---- Einstellungen an den ESP32 (über /api/einstellungen) -------------------------------------

const einstellTimer = {}

/** Schickt Einstellungen; gleiche Art (z. B. Helligkeit beim Ziehen) höchstens alle 0,15 s. */
export function einstellen(werte, schluessel = Object.keys(werte).join()) {
  clearTimeout(einstellTimer[schluessel])
  einstellTimer[schluessel] = setTimeout(async () => {
    try {
      zustand.status = await postJson('/api/einstellungen', werte)
      zustand.verbunden = true
      zustand.meldung = ''
    } catch (e) {
      zustand.meldung = e.message
    }
  }, 150)
}

/** Messwerte zurücksetzen (Test M2). */
export async function messwerteZuruecksetzen() {
  try { await postJson('/api/reset'); await statusLaden() } catch (e) { zustand.meldung = e.message }
}

// ---- Status jede Sekunde (Drehzahl, Messwerte M2) ------------------------------------------------

let ersterStatus = true

export async function statusLaden() {
  try {
    const s = await getJson('/api/status')
    zustand.status = s
    zustand.verbunden = true
    if (ersterStatus) {                       // Einstellungen einmal vom ESP32 übernehmen
      ersterStatus = false
      zustand.rueckwaerts = s.rueckwaerts
      zustand.hell = s.hell
      zustand.streifenN = s.streifen_n
      zustand.takt = s.takt_khz
      if (s.version === 'v3') {               // nur Firmware v3 kennt diese Werte
        zustand.licht = s.licht
        zustand.fps = s.bildms > 0 ? Math.round(1000 / s.bildms) : 0
        zustand.versatz = s.versatz_grad
      } else {
        // Firmware v2 startet mit 90° und ohne «Drehrichtung umkehren»: App setzt den Standard
        zustand.rueckwaerts = STANDARD.rueckwaerts
        einstellen({ versatz: STANDARD.versatz, rueckwaerts: STANDARD.rueckwaerts ? 1 : 0 })
      }
      // Zeigt das Display noch nichts (frisch eingeschaltet), gleich den Start-Inhalt senden
      if (!s.tabelle_n) aktualisieren(true)
    }
    // Modus immer vom ESP32 übernehmen (ein neues Bild schaltet z. B. von «streifen» auf «bild»)
    zustand.modus = s.modus === 'streifen' ? 'streifen' : (s.modus === 'aus' ? 'aus' : 'bild')
  } catch (e) {
    zustand.verbunden = false
  }
}
