// POV_Firmware_v3 – zeigt ein Bild ODER eine Animation (GIF) aus der Tabelle des Konverters und dient als Messwerkzeug für Ziel M2
// v3 (13.12.2026, für die POV-App): gleich wie v2, dazu NEU:
//   - Hall-Versatz ab Start 270 Grad (Standard der App)
//   - Animation: bis BILDER_MAX Tabellen hintereinander (POST /animation?ms=100,80,...), jede mit eigener Anzeigedauer
//   - Lichter an/aus ohne die Tabelle zu verlieren:  /set?licht=0  bzw.  /set?licht=1
//   - GIF-Tempo für alle Bilder gleich setzen:       /set?bildms=100   (0 = Zeiten aus dem GIF)
//   - Tabellenspeicher wird beim Start aus dem Heap geholt (grösser als in v2, siehe TABELLE_BYTES)
//   - /status meldet zusätzlich: version, licht, bilder, bild_aktuell, bilder_max, bildms
//   Alles aus v2 (Adressen, Messwerte, Notzugang, OTA) funktioniert unverändert.
// v2 (08.12.2026): Hall-Versatz ab Start 90 Grad statt 0 (Bilder waren um 90 Grad verdreht). Sonst gleich wie POV_Firmware.
//   Falls das Bild jetzt in die andere Richtung um 90 Grad verdreht ist: unten bei versatzGrad 270 statt 90 eintragen.
//   Zum Ausprobieren ohne neues Hochladen: in der App Test M2 > Weitere > Hall-Versatz (gilt bis zum nächsten Neustart).
// Stand 07.12.2026. Grundlage: POV_Test_Rotor (WLAN, OTA, Pins), Konverter (Tabellenformat), Ziel M1 (Arm B = Zeile k + N/2)
// Board: "ESP32 Dev Module"   Serieller Monitor: 115200 Baud
//
// Pins (Anleitung Verkabelung v6, wie POV_Test_Rotor):
//   Arm A: Takt G18, Daten G23  -> Hardware-SPI "VSPI" (SPI3_HOST)
//   Arm B: Takt G14, Daten G13  -> Hardware-SPI "HSPI" (SPI2_HOST)
//   Hall:  G4 (INPUT_PULLUP), 0 = Magnet erkannt
//   Beide Arme haben eine eigene SPI-Schnittstelle und werden GLEICHZEITIG gesendet (DMA).
//
// Was gesendet wird (pro Arm und Stellung, LED-Protokoll wie in POV_Test_Rotor):
//   Startrahmen 4 Bytes 0x00 | pro LED 4 Bytes: 0xFF (5-Bit-Helligkeit voll), Blau, Grün, Rot | Endrahmen 4 Bytes 0x00
//   -> RAHMEN = 4 + 21 * 4 + 4 = 92 Bytes
//
// Modi:
//   bild      Tabelle aus dem Konverter: N * 21 * 3 Bytes (R, G, B), Stellung für Stellung. N = Bytes / 63.
//   streifen  Ziel M2: Muster mit N Stellungen, gerade Stellung alle LEDs weiss (Farbwert 64), ungerade aus.
//             Keine Tabelle nötig, N frei wählbar (gerade Zahl).
//   aus       alle LEDs aus
//
// Zeitablauf: Der Hall-Sensor liefert die Umdrehungsdauer T. Die Stellung ist k = (Zeit seit Hall-Impuls) * N / T.
//   Ohne Hall-Impuls seit 0,5 s (Stillstand) rechnet die Firmware mit T = 66,7 ms (900 U/min),
//   damit die Sendezeit auch im Stillstand gemessen werden kann.
//
// Messwerte für Ziel M2 (GET /status):
//   sende_min/max/mittel  Zeit vom Start bis Ende des Sendens EINER Stellung (beide Arme), gemessen mit micros()
//   zu_spaet              wie oft eine Stellung erst nach dem Ende ihres Zeitfensters fertig gesendet war
//   takt_ist_khz          Takt, den die SPI-Hardware wirklich erzeugt (80 MHz geteilt durch eine ganze Zahl)
//
// Schnittstelle (wird von der App benutzt, Laptop im WLAN "POV-Display"):
//   GET  /status                   Messwerte und Einstellungen als JSON
//   GET  /set?modus=streifen&n=576&takt=8000&versatz=0&rueckwaerts=0&hell=50   (jede Angabe einzeln möglich)
//   GET  /reset                    Messwerte zurücksetzen
//   POST /tabelle                  Datei (multipart, Feld "datei") mit der Tabelle -> Modus "bild"
//   POST /animation?ms=100,80,…    NEU v3: Datei mit mehreren Tabellen hintereinander (Bild 0, Bild 1, …);
//                                  Anzahl Bilder = Anzahl Zahlen in ms, N = Bytes / (Bilder * 63) -> Modus "bild"
//   GET  /set?licht=0|1&bildms=…   NEU v3: Lichter aus/an, GIF-Tempo (0 = wie im GIF)
//   GET  /                         Notzugang: einfache Seite mit allen Einstellungen, falls die App nicht läuft
//
// OTA: Arduino IDE -> Werkzeuge -> Port -> Netzwerk-Port "pov-display" -> Hochladen.
//   Die IDE fragt nach dem OTA-Passwort (steht in wlan_geheim.h). Ohne dieses Passwort kann
//   niemand eine Firmware hochladen, auch wer im WLAN ist nicht.
//   Jedes neue Programm muss WLAN + OTA (mit Passwort) wieder enthalten, sonst geht OTA nicht mehr.
//
// Passwörter: stehen NICHT in dieser Datei, sondern in wlan_geheim.h im selben Ordner.
//   wlan_geheim.h kommt nicht auf GitHub (.gitignore). Fehlt sie: wlan_geheim_beispiel.h kopieren,
//   die Kopie in wlan_geheim.h umbenennen und eigene Passwörter eintragen.

#include <WiFi.h>
#include <ArduinoOTA.h>
#include <WebServer.h>
#include "driver/spi_master.h"
#include "esp_heap_caps.h"

#if __has_include("wlan_geheim.h")
#include "wlan_geheim.h"                // WLAN_PASSWORT, OTA_PASSWORT
#else
#error "wlan_geheim.h fehlt: wlan_geheim_beispiel.h kopieren, in wlan_geheim.h umbenennen und Passwoerter eintragen"
#endif

const char* WLAN_NAME = "POV-Display";
WebServer web(80);

const int n = 21;                       // LEDs pro Arm
const int HALL = 4;
const int TAKT_A = 18, DATEN_A = 23;    // Arm A
const int TAKT_B = 14, DATEN_B = 13;    // Arm B
const int RAHMEN = 4 + n * 4 + 4;       // Bytes pro Arm und Stellung
const int N_MAX_BILD = 720;             // grösste Tabelle für EIN Bild (720 * 63 = 45 KB, wie v2)
const int N_MAX_STREIFEN = 20000;
const uint32_t T_STILLSTAND = 66667;    // µs, entspricht 900 U/min

// NEU v3: Speicher für mehrere Tabellen (Animation). Bei N = 144 braucht ein Bild 144 * 63 = 9072 Bytes.
// BILDER_MAX muss zu pov.max-bilder in application.properties (Backend) passen.
const int BILDER_MAX = 10;
const size_t TABELLE_BYTES = (size_t)BILDER_MAX * 144 * n * 3;   // 90 720 Bytes (v2: 45 360 als festes Array)
uint8_t* tabelle = nullptr;             // wird in setup() aus dem Heap geholt
size_t tabelleGroesse = 0;              // so viele Bytes konnten wirklich reserviert werden

// ---- Einstellungen (von der Webseite gesetzt, von der Anzeige gelesen) --------
enum { AUS = 0, BILD = 1, STREIFEN = 2 };
volatile int modus = AUS;
volatile int tabelleN = 0;
volatile int streifenN = 144;
volatile int taktKHz = 4000;
volatile bool taktNeu = true;
volatile float versatzGrad = 270;        // Hall-Versatz in Grad (v3: 270 = Standard der App; v2: 90)
volatile bool rueckwaerts = true;       // Drehrichtung umkehren (Zeilen rückwärts). Standard an: der Motor
                                        // dreht andersherum als in der Rechnung, sonst ist das Bild gespiegelt
volatile int hell = 50;                 // Prozent, nur Modus "bild"
volatile bool anhalten = false, angehalten = false;

// ---- NEU v3: Lichter und Animation ------------------------------------------------
volatile bool licht = true;             // false = alle LEDs aus, Tabelle bleibt gespeichert
volatile int bilderAnzahl = 1;          // 1 = normales Bild, mehr = Animation
volatile int bildAktuell = 0;           // welches Bild gerade gezeigt wird
uint16_t bildMs[BILDER_MAX];            // Anzeigedauer jedes Bildes in ms (aus dem GIF)
volatile int bildmsFix = 0;             // > 0: alle Bilder gleich lang (Einstellung GIF-Tempo)

// ---- Hall-Sensor --------------------------------------------------------------
portMUX_TYPE hallLock = portMUX_INITIALIZER_UNLOCKED;
volatile uint32_t hallZeit = 0, hallDauer = 0, hallImpulse = 0;

void IRAM_ATTR hallImpuls() {
  uint32_t t = micros();
  uint32_t d = t - hallZeit;
  if (d < 20000) return;                // Prellen ignorieren (über 3000 U/min unmöglich)
  portENTER_CRITICAL_ISR(&hallLock);
  hallDauer = d;
  hallZeit = t;
  hallImpulse++;
  portEXIT_CRITICAL_ISR(&hallLock);
}

// ---- Messwerte --------------------------------------------------------------
volatile uint32_t sendeMin = 0xFFFFFFFF, sendeMax = 0, zuSpaet = 0, gesendet = 0;
volatile uint64_t sendeSumme = 0;
volatile uint32_t taktIstKHz = 0;
volatile bool dreht = false;
volatile uint32_t aktT = T_STILLSTAND;
volatile bool resetWunsch = false;

// ---- SPI ----------------------------------------------------------------------
spi_device_handle_t geraetA = nullptr, geraetB = nullptr;
uint8_t* pufferA;
uint8_t* pufferB;
spi_transaction_t transA, transB;

void spiBus(spi_host_device_t host, int takt, int daten) {
  spi_bus_config_t b;
  memset(&b, 0, sizeof(b));
  b.mosi_io_num = daten;
  b.miso_io_num = -1;
  b.sclk_io_num = takt;
  b.quadwp_io_num = -1;
  b.quadhd_io_num = -1;
  b.max_transfer_sz = RAHMEN;
  esp_err_t e = spi_bus_initialize(host, &b, SPI_DMA_CH_AUTO);
  if (e != ESP_OK) Serial.printf("Fehler spi_bus_initialize: %d\n", e);
}

void spiGeraet(spi_host_device_t host, spi_device_handle_t* g, int hz) {
  if (*g) { spi_bus_remove_device(*g); *g = nullptr; }
  spi_device_interface_config_t d;
  memset(&d, 0, sizeof(d));
  d.mode = 0;
  d.clock_speed_hz = hz;
  d.spics_io_num = -1;
  d.queue_size = 1;
  esp_err_t e = spi_bus_add_device(host, &d, g);
  if (e != ESP_OK) Serial.printf("Fehler spi_bus_add_device: %d\n", e);
}

// Schreibt die Farben der Stellung k in den Puffer eines Arms.
void fuellen(uint8_t* p, int k, int m) {
  uint8_t* q = p + 4;
  for (int i = 0; i < n; i++) {
    uint8_t r = 0, g = 0, b = 0;
    if (m == STREIFEN) {
      uint8_t w = (k % 2 == 0) ? 64 : 0;
      r = g = b = w;
    } else if (m == BILD) {
      // v3: Bild Nummer bildAktuell beginnt bei bildAktuell * tabelleN * 63 (bei einem Bild: 0)
      const uint8_t* c = &tabelle[((size_t)bildAktuell * tabelleN + k) * n * 3 + i * 3];
      r = c[0] * hell / 100;
      g = c[1] * hell / 100;
      b = c[2] * hell / 100;
    }
    q[0] = 0xFF; q[1] = b; q[2] = g; q[3] = r;   // Reihenfolge B, G, R
    q += 4;
  }
}

// Sendet beide Puffer gleichzeitig und gibt die Sendezeit in µs zurück.
uint32_t senden() {
  uint32_t start = micros();
  spi_device_queue_trans(geraetA, &transA, portMAX_DELAY);
  spi_device_queue_trans(geraetB, &transB, portMAX_DELAY);
  spi_transaction_t* r;
  spi_device_get_trans_result(geraetA, &r, portMAX_DELAY);
  spi_device_get_trans_result(geraetB, &r, portMAX_DELAY);
  return micros() - start;
}

void alleAus() {
  fuellen(pufferA, 0, AUS);
  fuellen(pufferB, 0, AUS);
  senden();
}

// ---- Anzeige: läuft allein auf Kern 1 -------------------------------------------
void anzeige(void*) {
  pufferA = (uint8_t*)heap_caps_calloc(RAHMEN, 1, MALLOC_CAP_DMA);
  pufferB = (uint8_t*)heap_caps_calloc(RAHMEN, 1, MALLOC_CAP_DMA);
  memset(&transA, 0, sizeof(transA));
  memset(&transB, 0, sizeof(transB));
  transA.length = RAHMEN * 8; transA.tx_buffer = pufferA;
  transB.length = RAHMEN * 8; transB.tx_buffer = pufferB;
  spiBus(SPI3_HOST, TAKT_A, DATEN_A);
  spiBus(SPI2_HOST, TAKT_B, DATEN_B);

  int letzteK = -1;
  int letzterModus = -1;
  uint32_t virtStart = micros();
  uint32_t bildSeit = millis();                  // v3: seit wann das gewünschte Bild gilt
  int wunschBild = 0;                            // v3: dieses Bild ist laut Zeit dran

  for (;;) {
    if (anhalten) { angehalten = true; vTaskDelay(1); continue; }
    angehalten = false;

    if (taktNeu) {
      taktNeu = false;
      int hz = taktKHz * 1000;
      spiGeraet(SPI3_HOST, &geraetA, hz);
      spiGeraet(SPI2_HOST, &geraetB, hz);
      taktIstKHz = spi_get_actual_clock(80000000, hz, 128) / 1000;
      resetWunsch = true;
      letzteK = -1;
    }
    if (resetWunsch) {
      resetWunsch = false;
      sendeMin = 0xFFFFFFFF; sendeMax = 0; sendeSumme = 0; gesendet = 0; zuSpaet = 0;
    }

    int m = modus;
    int N = (m == STREIFEN) ? streifenN : (m == BILD ? tabelleN : 0);
    if (!licht) N = 0;                           // v3: Lichter aus -> wie "aus", Tabelle bleibt
    if (m != letzterModus) { letzterModus = m; letzteK = -1; }
    if (N < 2) {
      if (letzteK != -2) { alleAus(); letzteK = -2; }
      vTaskDelay(5);
      continue;
    }

    // Zeit seit dem letzten Hall-Impuls und Umdrehungsdauer
    uint32_t t0, T;
    portENTER_CRITICAL(&hallLock);
    t0 = hallZeit; T = hallDauer;
    portEXIT_CRITICAL(&hallLock);
    uint32_t jetzt = micros();
    bool d = (jetzt - t0) < 500000 && T > 0 && T < 500000;
    dreht = d;
    if (!d) {                                    // Stillstand: mit 900 U/min weiterrechnen
      T = T_STILLSTAND;
      if (jetzt - virtStart >= T) virtStart += T * ((jetzt - virtStart) / T);
      t0 = virtStart;
    }
    aktT = T;

    uint32_t dt = jetzt - t0;
    int k = (int)(((uint64_t)dt * N) / T);
    if (k >= N) k %= N;                          // Rotor langsamer geworden: weiter im Kreis
    if (k == letzteK) continue;

    // v3: Animation. Nach Ablauf der Anzeigedauer ist das nächste Bild dran. Gewechselt wird erst,
    // wenn eine neue Umdrehung beginnt (k kleiner als vorher), damit kein Bild halb alt, halb neu ist.
    int anzahl = bilderAnzahl;
    if (m == BILD && anzahl > 1) {
      if (wunschBild >= anzahl) wunschBild = 0;  // neue Animation mit weniger Bildern
      uint32_t dauer = bildmsFix > 0 ? bildmsFix : bildMs[wunschBild];
      if (millis() - bildSeit >= dauer) { bildSeit = millis(); wunschBild = (wunschBild + 1) % anzahl; }
      if (k < letzteK && bildAktuell != wunschBild) bildAktuell = wunschBild;
    } else {
      wunschBild = 0; bildAktuell = 0; bildSeit = millis();
    }
    letzteK = k;

    // Zeile für Arm A und Arm B (M1: Arm B = Zeile k + N/2)
    int kA = rueckwaerts ? (N - k) % N : k;
    int v = (int)lroundf(versatzGrad / 360.0f * N);
    kA = ((kA + v) % N + N) % N;
    int kB = (kA + N / 2) % N;
    fuellen(pufferA, kA, m);
    fuellen(pufferB, kB, m);

    uint32_t s = senden();
    uint32_t ende = t0 + (uint32_t)(((uint64_t)(k + 1) * T) / N);   // Ende des Zeitfensters
    if ((int32_t)(micros() - ende) > 0) zuSpaet++;
    if (s < sendeMin) sendeMin = s;
    if (s > sendeMax) sendeMax = s;
    sendeSumme += s;
    gesendet++;
  }
}

// ---- Webseite und Schnittstelle: läuft auf Kern 0 --------------------------------
const char* modusText(int m) { return m == BILD ? "bild" : (m == STREIFEN ? "streifen" : "aus"); }

String statusJson() {
  uint32_t T = aktT;
  int m = modus;
  int N = (m == STREIFEN) ? streifenN : (m == BILD ? tabelleN : 0);
  uint32_t g = gesendet;
  String j = "{";
  j += "\"modus\":\"" + String(modusText(m)) + "\"";
  j += ",\"n_stellungen\":" + String(N);
  j += ",\"tabelle_n\":" + String(tabelleN);
  j += ",\"streifen_n\":" + String(streifenN);
  j += ",\"takt_khz\":" + String(taktKHz);
  j += ",\"takt_ist_khz\":" + String(taktIstKHz);
  j += ",\"dreht\":" + String(dreht ? "true" : "false");
  j += ",\"umdrehung_us\":" + String(T);
  j += ",\"drehzahl\":" + String(dreht ? 60000000.0 / T : 0.0, 1);
  j += ",\"stellung_us\":" + String(N > 0 ? (double)T / N : 0.0, 1);
  j += ",\"sende_min_us\":" + String(g ? sendeMin : 0);
  j += ",\"sende_max_us\":" + String(g ? sendeMax : 0);
  j += ",\"sende_mittel_us\":" + String(g ? (double)sendeSumme / g : 0.0, 1);
  j += ",\"gesendet\":" + String(g);
  j += ",\"zu_spaet\":" + String(zuSpaet);
  j += ",\"hall_impulse\":" + String(hallImpulse);
  j += ",\"versatz_grad\":" + String(versatzGrad, 1);
  j += ",\"rueckwaerts\":" + String(rueckwaerts ? "true" : "false");
  j += ",\"hell\":" + String(hell);
  j += ",\"version\":\"v3\"";                                        // v3: neue Angaben
  j += ",\"licht\":" + String(licht ? "true" : "false");
  j += ",\"bilder\":" + String(bilderAnzahl);
  j += ",\"bild_aktuell\":" + String(bildAktuell);
  j += ",\"bilder_max\":" + String(tabelleGroesse / (144 * n * 3));
  j += ",\"bildms\":" + String(bildmsFix);
  j += "}";
  return j;
}

void sendeStatus() { web.send(200, "application/json", statusJson()); }

void einstellen() {
  String fehler = "";
  if (web.hasArg("modus")) {
    String m = web.arg("modus");
    if (m == "aus") modus = AUS;
    else if (m == "streifen") modus = STREIFEN;
    else if (m == "bild") { if (tabelleN > 0) modus = BILD; else fehler = "Keine Tabelle geladen"; }
    else fehler = "Unbekannter Modus";
  }
  if (web.hasArg("n")) {
    int N = web.arg("n").toInt();
    if (N >= 2 && N <= N_MAX_STREIFEN && N % 2 == 0) { streifenN = N; resetWunsch = true; }
    else fehler = "N muss gerade sein und zwischen 2 und " + String(N_MAX_STREIFEN) + " liegen";
  }
  if (web.hasArg("takt")) {
    int t = web.arg("takt").toInt();
    if (t >= 100 && t <= 40000) { taktKHz = t; taktNeu = true; }
    else fehler = "Takt zwischen 100 und 40000 kHz";
  }
  if (web.hasArg("versatz")) versatzGrad = web.arg("versatz").toFloat();
  if (web.hasArg("rueckwaerts")) rueckwaerts = web.arg("rueckwaerts") == "1" || web.arg("rueckwaerts") == "true";
  if (web.hasArg("hell")) hell = constrain(web.arg("hell").toInt(), 0, 100);
  if (web.hasArg("licht")) licht = web.arg("licht") == "1" || web.arg("licht") == "true";   // v3
  if (web.hasArg("bildms")) bildmsFix = constrain(web.arg("bildms").toInt(), 0, 10000);    // v3

  if (web.hasArg("zurueck")) { web.sendHeader("Location", "/"); web.send(303); return; }
  if (fehler.length()) { web.send(400, "application/json", "{\"fehler\":\"" + fehler + "\"}"); return; }
  sendeStatus();
}

void zuruecksetzen() {
  resetWunsch = true;
  if (web.hasArg("zurueck")) { web.sendHeader("Location", "/"); web.send(303); return; }
  web.send(200, "application/json", "{\"ok\":true}");
}

// Tabelle empfangen (multipart). Während dem Empfang ist die Anzeige angehalten.
size_t empfangen = 0;
bool empfangOk = false;

void tabelleTeil() {
  HTTPUpload& u = web.upload();
  if (u.status == UPLOAD_FILE_START) {
    anhalten = true;
    uint32_t t = millis();
    while (!angehalten && millis() - t < 500) delay(1);
    empfangen = 0;
    empfangOk = true;
  } else if (u.status == UPLOAD_FILE_WRITE) {
    if (empfangen + u.currentSize > tabelleGroesse) empfangOk = false;   // v3: Speicher aus dem Heap
    else { memcpy(tabelle + empfangen, u.buf, u.currentSize); empfangen += u.currentSize; }
  } else if (u.status == UPLOAD_FILE_ABORTED) {
    empfangOk = false;
    anhalten = false;
  }
}

void tabelleFertig() {
  int z = n * 3;
  String fehler = "";
  if (!empfangOk) fehler = "Tabelle zu gross (max. N = " + String(N_MAX_BILD) + ") oder Abbruch";
  else if (empfangen == 0 || empfangen % z != 0) fehler = "Grösse ist kein Vielfaches von 63 Bytes";
  else if (empfangen / z > N_MAX_BILD) fehler = "Tabelle zu gross (max. N = " + String(N_MAX_BILD) + ")";
  else if ((empfangen / z) % 2 != 0) fehler = "N muss gerade sein";
  if (fehler.length()) {
    if (tabelleN > 0 && modus == BILD) modus = AUS;   // Teile der alten Tabelle können überschrieben sein
    tabelleN = 0;
    anhalten = false;
    web.send(400, "application/json", "{\"fehler\":\"" + fehler + "\"}");
    return;
  }
  tabelleN = empfangen / z;
  bilderAnzahl = 1;                                  // v3: normales Bild = 1 Bild
  bildAktuell = 0;
  modus = BILD;
  resetWunsch = true;
  anhalten = false;
  if (web.hasArg("zurueck")) { web.sendHeader("Location", "/"); web.send(303); return; }
  sendeStatus();
}

// v3: Animation empfangen. Gleicher Empfang wie /tabelle (tabelleTeil), nur die Prüfung am Schluss ist anders.
// In der Adresse steht ms=100,80,120: so viele Zahlen, so viele Bilder.
void animationFertig() {
  int z = n * 3;
  String fehler = "";

  // ---- Anzeigedauern aus der Adresse lesen ----
  uint16_t ms[BILDER_MAX];
  int bilder = 0;
  String liste = web.arg("ms");
  int start = 0;
  while (start < (int)liste.length() && bilder <= BILDER_MAX) {
    int komma = liste.indexOf(',', start);
    if (komma < 0) komma = liste.length();
    if (bilder < BILDER_MAX) ms[bilder] = constrain(liste.substring(start, komma).toInt(), 20, 10000);
    bilder++;
    start = komma + 1;
  }

  // ---- prüfen ----
  if (!empfangOk) fehler = "Animation zu gross (Speicher " + String(tabelleGroesse) + " Bytes) oder Abbruch";
  else if (bilder < 1 || bilder > BILDER_MAX) fehler = "Anzahl Bilder zwischen 1 und " + String(BILDER_MAX);
  else if (empfangen == 0 || empfangen % (bilder * z) != 0) fehler = "Grösse passt nicht zu " + String(bilder) + " Bildern";
  else if ((empfangen / (bilder * z)) % 2 != 0) fehler = "N muss gerade sein";
  if (fehler.length()) {
    if (tabelleN > 0 && modus == BILD) modus = AUS;   // Teile der alten Tabelle können überschrieben sein
    tabelleN = 0;
    bilderAnzahl = 1;
    anhalten = false;
    web.send(400, "application/json", "{\"fehler\":\"" + fehler + "\"}");
    return;
  }

  // ---- übernehmen ----
  for (int b = 0; b < bilder; b++) bildMs[b] = ms[b];
  tabelleN = empfangen / (bilder * z);               // N pro Bild
  bilderAnzahl = bilder;
  bildAktuell = 0;
  modus = BILD;
  resetWunsch = true;
  anhalten = false;
  sendeStatus();
}

// Notzugang ohne App
void seite() {
  String h = "<!DOCTYPE html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width'>"
             "<title>POV-Display</title><style>body{font-family:sans-serif;margin:16px}input{width:90px}"
             "td{padding:2px 10px 2px 0}form{margin:10px 0}</style></head><body><h2>POV-Display (Notzugang)</h2>";
  h += "<p><a href='/'>Aktualisieren</a></p><pre>" + statusJson() + "</pre>";
  h += "<form action='/set'><input type='hidden' name='zurueck' value='1'>"
       "<button name='modus' value='bild'>Bild</button> <button name='modus' value='streifen'>Streifen</button> "
       "<button name='modus' value='aus'>Aus</button> "
       "<button name='licht' value='1'>Licht an</button> <button name='licht' value='0'>Licht aus</button></form>";
  h += "<form action='/set'><input type='hidden' name='zurueck' value='1'><table>"
       "<tr><td>Streifen N</td><td><input name='n' value='" + String(streifenN) + "'></td></tr>"
       "<tr><td>Takt [kHz]</td><td><input name='takt' value='" + String(taktKHz) + "'></td></tr>"
       "<tr><td>Versatz [Grad]</td><td><input name='versatz' value='" + String(versatzGrad, 1) + "'></td></tr>"
       "<tr><td>Rückwärts (0/1)</td><td><input name='rueckwaerts' value='" + String(rueckwaerts ? 1 : 0) + "'></td></tr>"
       "<tr><td>Helligkeit Bild [%]</td><td><input name='hell' value='" + String(hell) + "'></td></tr>"
       "</table><button>Übernehmen</button></form>";
  h += "<form action='/reset'><input type='hidden' name='zurueck' value='1'><button>Messwerte zurücksetzen</button></form>";
  h += "<form method='post' action='/tabelle?zurueck=1' enctype='multipart/form-data'>Tabelle (.bin): "
       "<input type='file' name='datei' style='width:auto'> <button>Hochladen</button></form>";
  h += "</body></html>";
  web.send(200, "text/html", h);
}

void webAufgabe(void*) {
  for (;;) {
    web.handleClient();
    ArduinoOTA.handle();
    vTaskDelay(1);
  }
}

void setup() {
  Serial.begin(115200);

  // v3: Tabellenspeicher holen, BEVOR das WLAN Speicher braucht. Klappt es nicht, wie v2 nur 45 KB.
  tabelle = (uint8_t*)heap_caps_malloc(TABELLE_BYTES, MALLOC_CAP_8BIT);
  tabelleGroesse = TABELLE_BYTES;
  if (!tabelle) {
    tabelleGroesse = (size_t)N_MAX_BILD * n * 3;
    tabelle = (uint8_t*)heap_caps_malloc(tabelleGroesse, MALLOC_CAP_8BIT);
  }
  Serial.printf("Tabellenspeicher: %u Bytes (%u Bilder mit N = 144)\n",
                (unsigned)tabelleGroesse, (unsigned)(tabelleGroesse / (144 * n * 3)));

  pinMode(HALL, INPUT_PULLUP);
  attachInterrupt(digitalPinToInterrupt(HALL), hallImpuls, FALLING);

  WiFi.softAP(WLAN_NAME, WLAN_PASSWORT);
  Serial.print("WLAN POV-Display, Adresse: ");
  Serial.println(WiFi.softAPIP());
  ArduinoOTA.setHostname("pov-display");
  ArduinoOTA.setPassword(OTA_PASSWORT);         // Firmware-Update nur mit Passwort (nicht jeder im WLAN)
  ArduinoOTA.onStart([]() { modus = AUS; });   // LEDs aus während dem Hochladen
  ArduinoOTA.begin();

  web.on("/", seite);
  web.on("/status", sendeStatus);
  web.on("/set", einstellen);
  web.on("/reset", zuruecksetzen);
  web.on("/tabelle", HTTP_POST, tabelleFertig, tabelleTeil);
  web.on("/animation", HTTP_POST, animationFertig, tabelleTeil);   // v3: gleicher Empfang, andere Prüfung
  web.begin();

  xTaskCreatePinnedToCore(anzeige, "anzeige", 4096, nullptr, 2, nullptr, 1);
  xTaskCreatePinnedToCore(webAufgabe, "web", 8192, nullptr, 1, nullptr, 0);
}

void loop() {
  vTaskDelete(nullptr);   // alles läuft in den beiden Aufgaben oben
}
