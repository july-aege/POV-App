package ch.idpa.povdisplay.service;

import org.springframework.stereotype.Service;
import ch.idpa.povdisplay.mathe.BildVorbereitung;
import ch.idpa.povdisplay.mathe.Grundwerte;
import ch.idpa.povdisplay.mathe.Platzierung;
import ch.idpa.povdisplay.mathe.Simulator;
import ch.idpa.povdisplay.mathe.Tabelle;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Base64;
import java.util.List;

/**
 * Bild -> Tabelle mit den Rechenklassen aus ch.idpa.povdisplay.mathe (Ziel M1, optional Ziel M3).
 * Die zuletzt berechnete Tabelle bleibt gespeichert, bis sie an den ESP32 geschickt wird.
 */
@Service
public class BildService {

    static final int ANZEIGE = 300;   // Grösse der Vorschaubilder in Pixeln

    private byte[] letzteTabelle;
    private String letzterName;

    public record Ergebnis(String name, boolean korrektur, int N, int n, int W, int bytes,
                           String original, String verkleinert, String simulation) { }

    public synchronized Ergebnis verarbeiten(String name, InputStream daten, boolean korrektur) throws IOException {
        BufferedImage original = ImageIO.read(daten);
        if (original == null) throw new IllegalArgumentException("Kein lesbares Bild (PNG oder JPG).");

        BufferedImage quadrat = BildVorbereitung.quadratZuschneiden(original);
        BufferedImage klein = BildVorbereitung.verkleinern(quadrat, Grundwerte.W);

        int[][][] T = Tabelle.berechnen(klein, korrektur);   // Ziel M1, optional Ziel M3
        letzteTabelle = Tabelle.bytes(T);
        letzterName = name;

        return new Ergebnis(name, korrektur, Grundwerte.N, Grundwerte.n, Grundwerte.W, letzteTabelle.length,
                png(skalieren(quadrat, false)), png(skalieren(klein, true)), png(Simulator.zeichnen(T, ANZEIGE)));
    }

    // ---- Startseite: Emoji, Text, Bild mit Position und Zoom ------------------------

    /**
     * Ergebnis für die Startseite. Die Tabelle selbst wird mitgeschickt (Base64),
     * damit das Frontend die Vorschau 1:1 aus denselben Bytes zeichnet, die der ESP32 bekommt.
     *   art      "bild" oder "gif"
     *   bilder   Anzahl Bilder (1 bei einem Bild, mehrere bei einem GIF)
     *   ms       Anzeigedauer jedes Bildes in ms (bei einem Bild: 0)
     *   tabelle  alle Tabellen hintereinander: bilder · N · n · 3 Bytes
     */
    public record Anzeige(String art, String name, boolean korrektur, int N, int n, int W,
                          int bilder, List<Integer> ms, int bytes, String tabelle) { }

    /**
     * Ein Bild (PNG/JPG, auch Text und Emoji aus dem Frontend) mit Position, Zoom und
     * Spiegeln in eine Tabelle umrechnen. Die Tabelle wird gespeichert (letzteTabelle).
     * einpassen = true (GIF): ganzes Bild in den Bildkreis statt quadratisch zuschneiden.
     */
    public synchronized Anzeige anzeigen(String name, byte[] daten, boolean korrektur, Platzierung.Lage lage,
                                         boolean einpassen) throws IOException {
        BufferedImage original = ImageIO.read(new ByteArrayInputStream(daten));
        if (original == null) throw new IllegalArgumentException("Kein lesbares Bild (PNG, JPG oder GIF).");

        int[][][] T = tabelleAusBild(original, korrektur, lage, einpassen);
        letzteTabelle = Tabelle.bytes(T);
        letzterName = name;
        return new Anzeige("bild", name, korrektur, Grundwerte.N, Grundwerte.n, Grundwerte.W,
                1, List.of(0), letzteTabelle.length, Base64.getEncoder().encodeToString(letzteTabelle));
    }

    /**
     * Die Schritte vom Originalbild bis zur Tabelle (wird auch für jedes GIF-Bild benutzt):
     *   zuschneiden → platzieren (spiegeln, zoomen, schieben) → verkleinern auf W × W → Tabelle
     */
    public static int[][][] tabelleAusBild(BufferedImage original, boolean korrektur, Platzierung.Lage lage) {
        return tabelleAusBild(original, korrektur, lage, false);
    }

    /**
     * Wie oben. einpassen = true (GIFs): statt zuschneiden das ganze Bild in den Bildkreis
     * einpassen (BildVorbereitung.inKreisEinpassen), damit nichts abgeschnitten wird.
     */
    public static int[][][] tabelleAusBild(BufferedImage original, boolean korrektur, Platzierung.Lage lage,
                                           boolean einpassen) {
        BufferedImage quadrat = einpassen
                ? BildVorbereitung.inKreisEinpassen(original)        // ganzes Bild im Kreis (GIF)
                : BildVorbereitung.quadratZuschneiden(original);     // Mitte, quadratisch, Transparenz = Schwarz
        BufferedImage platziert = Platzierung.platzieren(quadrat, lage);       // Position und Zoom
        BufferedImage klein = BildVorbereitung.verkleinern(platziert, Grundwerte.W);
        return Tabelle.berechnen(klein, korrektur);                             // Ziel M1, optional Ziel M3
    }

    /** Merkt sich eine Tabelle, die nicht von hier stammt (z. B. erstes GIF-Bild), für /api/tabelle. */
    public synchronized void merken(String name, byte[] tabelle) {
        letzterName = name;
        letzteTabelle = tabelle;
    }

    // ---- zuletzt berechnete Tabelle ---------------------------------------------------

    public synchronized byte[] letzteTabelle() {
        if (letzteTabelle == null) throw new IllegalStateException("Zuerst ein Bild hochladen.");
        return letzteTabelle;
    }

    public synchronized String letzterName() {
        return letzterName == null ? "bild" : letzterName;
    }

    // ---- nur Anzeige ----------------------------------------------------------

    static BufferedImage skalieren(BufferedImage bild, boolean pixelig) {
        BufferedImage out = new BufferedImage(ANZEIGE, ANZEIGE, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, pixelig
                ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
                : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(bild, 0, 0, ANZEIGE, ANZEIGE, null);
        g.dispose();
        return out;
    }

    static String png(BufferedImage bild) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(bild, "png", out);
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
    }
}
