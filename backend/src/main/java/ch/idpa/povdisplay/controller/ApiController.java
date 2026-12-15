package ch.idpa.povdisplay.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.fasterxml.jackson.databind.ObjectMapper;
import ch.idpa.povdisplay.client.Esp32Client;
import ch.idpa.povdisplay.gif.GifLeser;
import ch.idpa.povdisplay.gif.GifService;
import ch.idpa.povdisplay.mathe.Platzierung;
import ch.idpa.povdisplay.service.BildService;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/**
 * Schnittstelle für das Vue-Frontend (alle Adressen beginnen mit /api).
 *
 *   POST /api/anzeigen        Bild, GIF, Text oder Emoji (als PNG) hochladen, mit Position/Zoom/Spiegeln
 *                             umrechnen und gleich an den ESP32 schicken. Antwort: Tabelle(n) für die
 *                             1:1-Vorschau und der Status des ESP32 (oder "fehler_esp").
 *   POST /api/bild            Bild hochladen (Feld "datei", "korrektur" = true/false) -> Vorschau
 *   POST /api/senden          zuletzt berechnete Tabelle an den ESP32 schicken
 *   GET  /api/tabelle         zuletzt berechnete Tabelle als .bin herunterladen (Notzugang)
 *   GET  /api/status          Messwerte und Einstellungen des ESP32
 *   POST /api/einstellungen   z. B. {"modus":"streifen","n":576,"takt":8000}; "licht" (0/1, Lichter
 *                             an/aus) und "bildms" (GIF-Tempo) gehen nur mit Firmware v3
 *   POST /api/reset           Messwerte auf dem ESP32 zurücksetzen
 */
@RestController
@RequestMapping("/api")
public class ApiController {

    /** Diese Einstellungen gibt das Backend an den ESP32 weiter (GET /set?...). */
    static final List<String> ERLAUBT = List.of("modus", "n", "takt", "versatz", "rueckwaerts", "hell",
            "licht", "bildms");   // licht, bildms: nur Firmware v3

    private final BildService bilder;
    private final Esp32Client esp;
    private final GifService gifs;
    private final ObjectMapper json = new ObjectMapper();        // Text → JSON-Objekt

    public ApiController(BildService bilder, Esp32Client esp, GifService gifs) {
        this.bilder = bilder;
        this.esp = esp;
        this.gifs = gifs;
    }

    // ---- alles in einem Schritt (umrechnen + senden) -------------------------------------

    /**
     * Nimmt den Inhalt der Startseite an und zeigt ihn auf dem Display.
     *   datei      PNG/JPG/GIF (Text und Emoji zeichnet das Frontend als PNG)
     *   korrektur  Helligkeitskorrektur Ziel M3
     *   posX/posY  Verschiebung in LEDs, zoom in %, spiegeln = links/rechts tauschen
     *   senden     false = nur rechnen (Vorschau), nichts an den ESP32 schicken
     * Ist der ESP32 nicht erreichbar, kommt trotzdem die Vorschau zurück, dazu "fehler_esp".
     */
    @PostMapping("/anzeigen")
    public Map<String, Object> anzeigen(@RequestParam("datei") MultipartFile datei,
                                        @RequestParam(value = "korrektur", defaultValue = "true") boolean korrektur,
                                        @RequestParam(value = "posX", defaultValue = "0") double posX,
                                        @RequestParam(value = "posY", defaultValue = "0") double posY,
                                        @RequestParam(value = "zoom", defaultValue = "100") double zoom,
                                        @RequestParam(value = "spiegeln", defaultValue = "false") boolean spiegeln,
                                        @RequestParam(value = "senden", defaultValue = "true") boolean senden)
            throws IOException {
        String name = datei.getOriginalFilename() == null ? "bild" : datei.getOriginalFilename().replaceAll("\\.[^.]*$", "");
        byte[] daten = datei.getBytes();
        Platzierung.Lage lage = new Platzierung.Lage(posX, posY, zoom, spiegeln);

        // GIF mit mehreren Bildern → GifService, sonst wie ein normales Bild.
        // GIFs (auch mit nur einem Bild) werden ganz in den Kreis eingepasst statt zugeschnitten.
        BildService.Anzeige anzeige;
        boolean gif = GifLeser.istGif(daten);
        boolean animation = gif && GifLeser.anzahlBilder(daten) > 1;
        if (animation) {
            anzeige = gifs.verarbeiten(name, daten, korrektur, lage);
            bilder.merken(name, gifs.erstesBild());               // .bin-Download = erstes Bild
        } else {
            anzeige = bilder.anzeigen(name, daten, korrektur, lage, gif);
        }

        Map<String, Object> antwort = new LinkedHashMap<>();
        antwort.put("anzeige", anzeige);
        if (senden) {
            try {
                String status = animation
                        ? esp.animationSenden(name, gifs.letzteTabellen(), gifs.letzteMs())
                        : esp.tabelleSenden(name, bilder.letzteTabelle());
                antwort.put("esp", json.readTree(status));
            } catch (Esp32Client.EspFehler e) {
                antwort.put("fehler_esp", e.getMessage());          // Vorschau geht trotzdem
            }
        }
        return antwort;
    }

    // ---- einzelne Schritte, Status und Einstellungen ------------------------------------

    @PostMapping("/bild")
    public BildService.Ergebnis bild(@RequestParam("datei") MultipartFile datei,
                                     @RequestParam(value = "korrektur", defaultValue = "true") boolean korrektur)
            throws IOException {
        String name = datei.getOriginalFilename() == null ? "bild" : datei.getOriginalFilename().replaceAll("\\.[^.]*$", "");
        return bilder.verarbeiten(name, datei.getInputStream(), korrektur);
    }

    @PostMapping(value = "/senden", produces = MediaType.APPLICATION_JSON_VALUE)
    public String senden() {
        return esp.tabelleSenden(bilder.letzterName(), bilder.letzteTabelle());
    }

    @GetMapping("/tabelle")
    public ResponseEntity<byte[]> tabelle() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + bilder.letzterName() + "_tabelle.bin\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(bilder.letzteTabelle());
    }

    @GetMapping(value = "/status", produces = MediaType.APPLICATION_JSON_VALUE)
    public String status() {
        return esp.get("/status");
    }

    @PostMapping(value = "/einstellungen", produces = MediaType.APPLICATION_JSON_VALUE)
    public String einstellungen(@RequestBody Map<String, Object> werte) {
        StringJoiner query = new StringJoiner("&");
        for (String schluessel : ERLAUBT) {
            Object wert = werte.get(schluessel);
            if (wert != null) {
                query.add(schluessel + "=" + URLEncoder.encode(String.valueOf(wert), StandardCharsets.UTF_8));
            }
        }
        return esp.get("/set?" + query);
    }

    @PostMapping(value = "/reset", produces = MediaType.APPLICATION_JSON_VALUE)
    public String reset() {
        return esp.get("/reset");
    }

    // ---- Fehler als JSON {"fehler": "..."} zurückgeben -------------------------

    @ExceptionHandler(Esp32Client.EspFehler.class)
    public ResponseEntity<Map<String, String>> espFehler(Esp32Client.EspFehler e) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("fehler", e.getMessage()));
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<Map<String, String>> eingabeFehler(RuntimeException e) {
        return ResponseEntity.badRequest().body(Map.of("fehler", e.getMessage()));
    }
}
