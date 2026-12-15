// ============================================================================
//  zustand.js  –  alle Werte der Seite an einem Ort (alle Komponenten lesen hier)
// ============================================================================
//
//  "reactive" (Vue): ändert sich ein Wert, zeichnet Vue jede Stelle neu, die ihn benutzt.
//  "shallowRef": für grosse Byte-Reihen (Tabellen), Vue schaut nur, ob sie ersetzt werden.
// ============================================================================

import { reactive, shallowRef } from 'vue'

// Das Display zeigt seitenverkehrt: der Motor dreht andersherum als in der Rechnung angenommen.
// Test am Display 15.12.2026 (Matteo): ohne Spiegeln in der App war das Display gespiegelt,
// mit Spiegeln richtig. Darum spiegelt die App für «Nicht spiegeln» das Bild einmal,
// und die Vorschau zeichnet seitenverkehrt, damit sie zeigt, was das Display zeigt.
export const DISPLAY_SEITENVERKEHRT = true

// Standardwerte (auch für «Auf Standard zurücksetzen»)
export const STANDARD = {
  versatz: 270,          // Hall-Versatz in Grad (Anforderung: Start mit 270°)
  rueckwaerts: false,    // Drehrichtung umkehren
  nichtSpiegeln: true,   // Bild/Text auf dem Display seitenrichtig (Anforderung: Standard an)
  hell: 50,              // Helligkeit in % (Strom aus dem Akku)
  korrektur: true,       // Helligkeitskorrektur Ziel M3
  fps: 0,                // GIF-Tempo: 0 = Zeiten aus dem GIF
  modus: 'bild',         // Test M2: bild / streifen / aus
  streifenN: 144,        // Test M2: Anzahl Streifen (gerade)
  takt: 8000             // SPI-Takt in kHz
}

export const zustand = reactive({
  // ---- Verbindung zum ESP32 (über das Backend) ----
  status: null,              // letzte Antwort von /api/status
  verbunden: false,          // true, wenn die letzte Statusabfrage geklappt hat
  meldung: '',               // Fehlermeldung für den Benutzer (unten eingeblendet)

  // ---- Einstellungen ----
  licht: true,               // Lichter an/aus
  ...STANDARD,

  // ---- aktueller Inhalt ----
  // art: 'text' | 'emoji' | 'bild' | 'gif'
  inhalt: { art: 'text', text: 'HALLO IDPA', emoji: '', datei: null, name: 'Text' },
  textFarbe: '#ffe66b',
  lage: { posX: 0, posY: 0, zoom: 100 },   // Position und Zoom (gilt für den aktuellen Inhalt)
  textZeilen: [],            // gewählter Umbruch (für die Anzeige «Grösse»)
  fpsAusGif: 0,              // Bilder pro Sekunde laut GIF (Hinweis im Einstellungsfeld)
  laeuft: false,             // Backend rechnet gerade

  // ---- zuletzt hochgeladene Dateien (für die Kreise unter dem Upload-Feld) ----
  zuletzt: [],               // { id, name, url, gif, datei }

  // ---- Oberfläche ----
  einstellungenOffen: false,
  thema: 'dark'
})

// Tabelle, die die Vorschau gerade zeigt (Uint8Array, N · n · 3 Bytes)
export const vorschauTabelle = shallowRef(null)
