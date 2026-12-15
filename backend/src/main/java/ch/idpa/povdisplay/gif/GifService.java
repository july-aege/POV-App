package ch.idpa.povdisplay.gif;

/*
 * ============================================================================
 *  GifService.java  –  animiertes GIF → mehrere Tabellen
 * ============================================================================
 *
 *  Ablauf:
 *    1. GifLeser zerlegt das GIF in vollständige Bilder (mit Anzeigedauer).
 *    2. Hat das GIF mehr Bilder, als der ESP32 speichern kann (pov.max-bilder),
 *       werden gleichmässig verteilte Bilder ausgewählt. Die Zeit der
 *       weggelassenen Bilder wird dem vorherigen ausgewählten Bild zugerechnet,
 *       damit die Animation gleich lang dauert.
 *    3. Jedes Bild wird genau gleich wie ein normales Bild umgerechnet
 *       (BildService.tabelleAusBild: zuschneiden, platzieren, verkleinern, Tabelle).
 *    4. Alle Tabellen werden hintereinander in EINE Byte-Reihe geschrieben:
 *         | Bild 0: N · n · 3 Bytes | Bild 1: N · n · 3 Bytes | …
 *       Genau so speichert sie die Firmware v3 (POST /animation).
 */

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import ch.idpa.povdisplay.mathe.Grundwerte;
import ch.idpa.povdisplay.mathe.Platzierung;
import ch.idpa.povdisplay.mathe.Tabelle;
import ch.idpa.povdisplay.service.BildService;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

@Service
public class GifService {

    /** Höchstens so viele Bilder speichert die Firmware v3 (Speicher des ESP32). */
    private final int maxBilder;

    private byte[] letzteTabellen;          // alle Tabellen der letzten Animation
    private List<Integer> letzteMs;         // Anzeigedauer jedes Bildes in ms
    private String letzterName;

    public GifService(@Value("${pov.max-bilder:10}") int maxBilder) {
        this.maxBilder = Math.max(1, maxBilder);
    }

    /** Zerlegt das GIF und rechnet alle (ausgewählten) Bilder in Tabellen um. */
    public synchronized BildService.Anzeige verarbeiten(String name, byte[] daten, boolean korrektur,
                                                        Platzierung.Lage lage) throws IOException {
        List<GifLeser.Frame> alle = GifLeser.lesen(daten);                 // Schritt 1
        if (alle.isEmpty()) throw new IllegalArgumentException("Das GIF enthält keine Bilder.");
        List<GifLeser.Frame> frames = auswaehlen(alle, maxBilder);         // Schritt 2

        ByteArrayOutputStream alleTabellen = new ByteArrayOutputStream();
        List<Integer> ms = new ArrayList<>();
        for (GifLeser.Frame frame : frames) {                              // Schritt 3 für jedes Bild
            int[][][] T = BildService.tabelleAusBild(frame.bild(), korrektur, lage, true);   // ganz einpassen
            alleTabellen.writeBytes(Tabelle.bytes(T));                     // Schritt 4: hinten anhängen
            ms.add(frame.ms());
        }

        letzteTabellen = alleTabellen.toByteArray();
        letzteMs = ms;
        letzterName = name;
        return new BildService.Anzeige("gif", name, korrektur, Grundwerte.N, Grundwerte.n, Grundwerte.W,
                frames.size(), ms, letzteTabellen.length, Base64.getEncoder().encodeToString(letzteTabellen));
    }

    /**
     * Wählt höchstens max Bilder gleichmässig aus.
     * Beispiel: 30 Bilder, max = 10  →  Bild 0, 3, 6, …, 27; jedes behält die Zeit von 3 Bildern.
     */
    static List<GifLeser.Frame> auswaehlen(List<GifLeser.Frame> alle, int max) {
        if (alle.size() <= max) return alle;
        List<GifLeser.Frame> auswahl = new ArrayList<>();
        for (int j = 0; j < max; j++) {
            int von = (int) Math.floor((double) j * alle.size() / max);        // erstes Bild dieses Abschnitts
            int bis = (int) Math.floor((double) (j + 1) * alle.size() / max);  // erstes Bild des nächsten Abschnitts
            int summe = 0;
            for (int f = von; f < bis; f++) summe += alle.get(f).ms();          // Zeit des ganzen Abschnitts
            auswahl.add(new GifLeser.Frame(alle.get(von).bild(), summe));
        }
        return auswahl;
    }

    /** Erstes Bild der letzten Animation (für den Download der .bin-Datei). */
    public synchronized byte[] erstesBild() {
        if (letzteTabellen == null) throw new IllegalStateException("Zuerst ein GIF hochladen.");
        int groesse = Grundwerte.N * Grundwerte.n * 3;
        byte[] erstes = new byte[groesse];
        System.arraycopy(letzteTabellen, 0, erstes, 0, groesse);
        return erstes;
    }

    public synchronized byte[] letzteTabellen() {
        if (letzteTabellen == null) throw new IllegalStateException("Zuerst ein GIF hochladen.");
        return letzteTabellen;
    }

    public synchronized List<Integer> letzteMs() {
        return letzteMs;
    }

    public synchronized String letzterName() {
        return letzterName == null ? "gif" : letzterName;
    }

    public int maxBilder() {
        return maxBilder;
    }
}
