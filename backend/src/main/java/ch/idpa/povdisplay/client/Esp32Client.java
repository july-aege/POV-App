package ch.idpa.povdisplay.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Verbindung zum ESP32 (Schnittstelle siehe Kopf von POV_Firmware.ino).
 * Der Laptop muss im WLAN "POV-Display" sein.
 */
@Component
public class Esp32Client {

    /** Fehler, wenn der ESP32 nicht erreichbar ist oder eine Anfrage ablehnt. */
    public static class EspFehler extends RuntimeException {
        public EspFehler(String text) { super(text); }
    }

    private final HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)          // der ESP32-Webserver kann nur HTTP/1.1
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    private final String basis;

    public Esp32Client(@Value("${pov.esp-url}") String basis) {
        this.basis = basis;
    }

    /** GET-Anfrage, gibt die Antwort (JSON) als Text zurück. */
    public String get(String pfad) {
        HttpRequest r = HttpRequest.newBuilder(URI.create(basis + pfad))
                .timeout(Duration.ofSeconds(5)).GET().build();
        return senden(r);
    }

    /** Schickt die Tabelle als Datei (multipart, Feld "datei") an /tabelle. */
    public String tabelleSenden(String name, byte[] tabelle) {
        String grenze = "----povgrenze" + System.nanoTime();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        String kopf = "--" + grenze + "\r\n"
                + "Content-Disposition: form-data; name=\"datei\"; filename=\"" + name + "_tabelle.bin\"\r\n"
                + "Content-Type: application/octet-stream\r\n\r\n";
        body.writeBytes(kopf.getBytes(StandardCharsets.UTF_8));
        body.writeBytes(tabelle);
        body.writeBytes(("\r\n--" + grenze + "--\r\n").getBytes(StandardCharsets.UTF_8));

        HttpRequest r = HttpRequest.newBuilder(URI.create(basis + "/tabelle"))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "multipart/form-data; boundary=" + grenze)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                .build();
        return senden(r);
    }

    // ---- Animation (braucht Firmware v3) ---------------------------------------------

    /**
     * Schickt mehrere Tabellen (animiertes GIF) als EINE Datei an /animation.
     * Die Anzeigedauer jedes Bildes geht als Liste in der Adresse mit: /animation?ms=100,80,120
     * Die Datei enthält alle Tabellen hintereinander (Bild 0, Bild 1, …).
     */
    public String animationSenden(String name, byte[] tabellen, java.util.List<Integer> ms) {
        String liste = String.join(",", ms.stream().map(String::valueOf).toList());   // z. B. "100,80,120"
        String grenze = "----povgrenze" + System.nanoTime();                            // Trennlinie im multipart
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        String kopf = "--" + grenze + "\r\n"
                + "Content-Disposition: form-data; name=\"datei\"; filename=\"" + name + "_animation.bin\"\r\n"
                + "Content-Type: application/octet-stream\r\n\r\n";
        body.writeBytes(kopf.getBytes(StandardCharsets.UTF_8));
        body.writeBytes(tabellen);
        body.writeBytes(("\r\n--" + grenze + "--\r\n").getBytes(StandardCharsets.UTF_8));

        HttpRequest r = HttpRequest.newBuilder(URI.create(basis + "/animation?ms=" + liste))
                .timeout(Duration.ofSeconds(30))                     // mehrere Tabellen: etwas mehr Zeit
                .header("Content-Type", "multipart/form-data; boundary=" + grenze)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                .build();
        try {
            return senden(r);
        } catch (EspFehler e) {
            // Firmware v2 kennt /animation nicht → verständlicher Hinweis
            if (e.getMessage().contains("ESP32 meldet")) {
                throw new EspFehler(e.getMessage() + " (Für GIFs braucht es die Firmware v3: POV_Firmware_v3.ino)");
            }
            throw e;
        }
    }

    // ---- Hilfsmethoden ---------------------------------------------------------------

    private String senden(HttpRequest r) {
        try {
            HttpResponse<String> a = http.send(r, HttpResponse.BodyHandlers.ofString());
            if (a.statusCode() >= 400) throw new EspFehler("ESP32 meldet: " + a.body());
            // Das POV-Display antwortet immer mit Status 2xx und JSON ({...}). Alles andere kommt von
            // einem anderen Gerät mit derselben Adresse (z. B. ein Router, wenn der Laptop im falschen
            // WLAN ist) und darf nicht als Antwort des ESP32 gelten.
            if (a.statusCode() < 200 || a.statusCode() >= 300 || !a.body().stripLeading().startsWith("{")) {
                throw new EspFehler("Unter " + basis + " antwortet nicht das POV-Display. "
                        + "Ist der Laptop im WLAN «POV-Display»?");
            }
            return a.body();
        } catch (IOException e) {
            throw new EspFehler("ESP32 nicht erreichbar (" + basis + "). Ist der Laptop im WLAN «POV-Display»?");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new EspFehler("Abgebrochen");
        }
    }
}
