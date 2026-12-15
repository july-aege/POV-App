# POV-App

Web-App für das **POV-Display** (IDPA, BBZ Solothurn-Grenchen): Text, Emojis, Bilder und GIFs auswählen, als Vorschau ansehen und an das Display schicken. Die Startseite ist nach dem Mockup `08_Code/Mockup_Startseite.html` gebaut.

Stand 14.12.2026, erstellt mit Claude (KI), Auftrag Matteo.

## Aufbau

| Ordner | Inhalt |
|---|---|
| `frontend/` | Vue 3 (Vite): eine Startseite wie das Mockup |
| `backend/` | Spring Boot (Java 21+) |
| `firmware/` | `POV_Firmware_v3/POV_Firmware_v3.ino` (für GIFs nötig). Das ist der einzige Ort der Firmware v3: Änderungen nur hier machen. Passwörter in `wlan_geheim.h` (nur lokal, Vorlage `wlan_geheim_beispiel.h`). |

```
Browser (localhost:5173) -> Vue -> /api -> Spring Boot (localhost:8080) -> ESP32 (192.168.4.1)
```

## Einmal vorher (mit Internet!)

1. **Firmware v3 hochladen:** `firmware/POV_Firmware_v3/POV_Firmware_v3.ino` in der Arduino IDE öffnen, über USB oder OTA (Port «pov-display») hochladen. Ohne v3 geht alles ausser GIFs, «Lichter aus» behält dann die Tabelle nicht und das GIF-Tempo fehlt.
   - **Passwörter:** WLAN- und OTA-Passwort stehen in `firmware/POV_Firmware_v3/wlan_geheim.h`. Diese Datei ist absichtlich nicht auf GitHub. Fehlt sie: `wlan_geheim_beispiel.h` kopieren, in `wlan_geheim.h` umbenennen und eigene Passwörter eintragen (WLAN mindestens 8 Zeichen, OTA ein anderes Passwort).
   - **OTA mit Passwort:** Firmware-Updates über WLAN gehen nur mit dem OTA-Passwort (die Arduino IDE fragt danach). Wer nur im WLAN ist, kann keine eigene Firmware hochladen.
2. **Backend:** Ordner `backend` in IntelliJ öffnen (pom.xml wird erkannt), Maven lädt Spring Boot.
3. **Frontend:** im Ordner `frontend` im Terminal: `npm install`

## Starten

Laptop im WLAN «POV-Display» (Passwort: `WLAN_PASSWORT` in `firmware/POV_Firmware_v3/wlan_geheim.h`).

1. **Backend:** in IntelliJ `PovApplication.java` starten (oder im Ordner `backend`: `mvn spring-boot:run`)
2. **Frontend:** im Ordner `frontend`: `npm run dev`
3. **Browser:** http://localhost:5173

## Bedienung

Alles wird sofort angezeigt, ohne eigenen Senden-Knopf.

| Element | Was es tut |
|---|---|
| Emojis | antippen; «Alle» öffnet alle Emojis (Suche, Win + . geht auch) |
| Bild / GIF | Datei ins Feld ziehen oder klicken; die letzten 8 bleiben als Kreise darunter. Bilder werden quadratisch zugeschnitten, GIFs ganz in den Kreis eingepasst (nichts abgeschnitten) |
| Text | max. 15 Zeichen, «Anzeigen» oder Enter; Farbe fest oder eigener Farbwähler (mit Pipette) |
| Vorschau | zeigt 1:1, was das Display zeigt: gezeichnet aus derselben Tabelle, die der ESP32 bekommt, mit Helligkeit, Hall-Versatz, Drehrichtung, Lichter aus und Modus «Streifen» |
| Helligkeit | Regler unter der Vorschau |
| Zoom | Regler unter der Helligkeit: 50 bis 200 % (100 % = passend), gilt für den aktuellen Inhalt |
| Position | Knopf unter der Vorschau: verschieben in ganzen LEDs (1 LED = 7 mm) |
| Drehzahl | Kasten unter der Vorschau, Klick zeigt die Messwerte von Ziel M2 |
| Zahnrad ⚙️ | Hall-Versatz (Standard 270°), Nicht spiegeln (Standard an), Drehrichtung umkehren (Standard an), Helligkeitskorrektur Ziel M3, GIF-Geschwindigkeit, Test M2 (Modus, Streifen N, Takt), .bin herunterladen, auf Standard zurücksetzen |
| 🌙 / ☀️ | Dark / Light Mode |

## Wie ein Inhalt aufs Display kommt

1. **Sofort im Browser:** Inhalt zeichnen (Text/Emoji) bzw. Bild zuschneiden, platzieren, Tabelle rechnen → Vorschau. `frontend/src/lib/povMathe.js` hat dieselben Formeln wie das Paket `mathe` im Backend (geprüft mit `npm test`: gleiche Bytes).
2. **Nach 0,3 s Ruhe:** `POST /api/anzeigen` → Backend rechnet mit dem Paket `mathe` → ESP32 (`/tabelle` oder `/animation`)
3. **Danach** zeigt die Vorschau die Tabelle des Backends (bei GIFs alle Bilder nacheinander).

## Aufbau im Detail

### Backend

Java-Paket `ch.idpa.povdisplay`, Ordner `backend/src/main/java/ch/idpa/povdisplay/`

| Datei | Aufgabe |
|---|---|
| `PovApplication.java` | Startklasse (Spring Boot) |
| `mathe/` | Grundwerte, Umrechnung, Farbe, Tabelle, Helligkeit, Simulator, BildVorbereitung (zuschneiden, GIFs in den Kreis einpassen, verkleinern): die Formeln (Ziel M1, M3), Bild → Tabelle |
| `mathe/Platzierung.java` | spiegeln, zoomen, verschieben (vor dem Verkleinern) |
| `gif/GifLeser.java` | GIF in vollständige Einzelbilder zerlegen (mit Anzeigedauer) |
| `gif/GifService.java` | GIF-Bilder → Tabellen (höchstens `pov.max-bilder` = 10) |
| `service/BildService.java` | Bild → Tabelle: `anzeigen()`, `tabelleAusBild()`, `merken()`, Record `Anzeige` |
| `controller/ApiController.java` | Adressen `/api/…` (`POST /api/anzeigen`, `/status`, `/einstellungen` mit `licht`, `bildms` …) |
| `client/Esp32Client.java` | Verbindung zum ESP32 (`/tabelle`, `/animation`, `/set`, `/status`); nimmt nur Antworten an, die wirklich vom POV-Display kommen (Status 2xx und JSON) |
| `application.properties` | (in `src/main/resources`) `pov.esp-url`, `pov.max-bilder=10` |

### Frontend

Ordner `frontend/src/`

| Ordner / Datei | Aufgabe |
|---|---|
| `components/` | Oberfläche (Vue-Komponenten, z. B. KopfZeile, VorschauKarte, EinstellungenPanel) |
| `lib/` | Rechnen und Zeichnen: `text.js` (Text), `gif.js` (GIF-Vorschau), `emoji.js`, `platzierung.js`, `povMathe.js`, `ledVorschau.js` |
| `services/` | `anzeige.js` (Ablauf Inhalt → Vorschau → Backend), `api.js` (Anfragen ans Backend) |
| `stores/` | `zustand.js` (alle Werte der Seite) |
| `data/` | `emojis.js` (alle Emojis) |
| `App.vue`, `style.css` | Aufbau der Startseite, Aussehen |

Werkzeuge (im Ordner `frontend`):

| Befehl | Was er tut |
|---|---|
| `npm run lint` | Code prüfen (ESLint), meldet wahrscheinliche Fehler, ändert nichts |
| `npm run format` | Aussehen vereinheitlichen (Prettier), nur `components/`, `App.vue`, `style.css` |
| `npm test` | `povMathe.js` gegen die .bin-Dateien von Java prüfen (Vitest, `tests/povMathe.test.js`); vorher einmal im Ordner `backend`: `mvn test` |

### Firmware v3

Versatz-Start 270°, `POST /animation` (bis 10 Bilder), `/set?licht=0|1`, `/set?bildms=…`, Tabellenspeicher 90 KB aus dem Heap, `/status` mit `version`, `licht`, `bilder`, `bild_aktuell`, `bilder_max`, `bildms`.

## Hinweise

- **Drehrichtung:** Der Motor dreht andersherum als in der Rechnung angenommen. Darum ist «Drehrichtung umkehren» Standard (App und Firmware), sonst ist das Bild auf dem Display gespiegelt. Die Vorschau ändert sich dadurch nicht (Motor und Firmware heben sich auf). Ist das Bild trotzdem gespiegelt: im Zahnrad umschalten; steht es auf dem Kopf: Hall-Versatz 90° statt 270°.
- Ohne Hall-Impuls (Stillstand) rechnet der ESP32 mit 900 U/min, das Bild läuft dann «virtuell».
- Mit Firmware v2 setzt die App beim Start den Hall-Versatz auf 270° (v2 startet mit 90°).
- Die Vorschau zeigt die Helligkeit so, wie die LEDs sie bekommen (Farbe · Helligkeit / 100).
- Browser und Java verkleinern Bilder verschieden (Zeichenfläche + 4 × 4-Mittel bzw. `SCALE_AREA_AVERAGING`). Bei Fotos und GIFs kann die Sofort-Vorschau darum minimal abweichen; nach 0,3 s zeigt sie die Tabelle des Backends. Die Rechnung selbst ist gleich (`npm test`).
- `r0` ist noch ein Platzhalter: nach dem Messen in `Grundwerte.java` UND `frontend/src/lib/povMathe.js` ändern.
- `BILDER_MAX` (Firmware) und `pov.max-bilder` (Backend) müssen gleich sein.
- Wer im WLAN «POV-Display» ist, kann Inhalte und Einstellungen ändern (App und Notzugang auf 192.168.4.1). Das WLAN-Passwort darum nur dem Team geben. Eine Firmware hochladen geht zusätzlich nur mit dem OTA-Passwort.
- Das neue WLAN-Passwort gilt erst, wenn die Firmware v3 mit `wlan_geheim.h` hochgeladen ist. Bis dahin gilt das Passwort der alten Firmware.

## Konverter allein (ohne App)

`backend/src/test/java/ch/idpa/povdisplay/mathe/KonverterTest.java` (im Ordner `backend`: `mvn test`). Bilder aus `backend/testbilder`, Ergebnis in `backend/ausgabe`: Tabellen `.bin`, Vergleichsbilder und das verkleinerte Bild `_klein.png` für `npm test`.
