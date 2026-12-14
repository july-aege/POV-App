package ch.idpa.povdisplay.mathe;

/*
 * ============================================================================
 *  KonverterTest.java  –  Konverter ohne App (ersetzt das frühere Main.java)
 * ============================================================================
 *
 *  Starten: Rechtsklick auf diese Datei > "Run 'KonverterTest'"
 *           (oder im Ordner backend: mvn test)
 *
 *  Was passiert?
 *    - Konsole: Grundwerte, Korrekturfaktoren f_i (Ziel M3) und das Rechenbeispiel
 *      Stellung k = 50, LED i = 10 mit allen Zwischenwerten (Ziel M1).
 *    - Für JEDES Bild im Ordner "testbilder":
 *        ausgabe/<name>_vergleich.png      Original | verkleinert | Simulation
 *        ausgabe/<name>_tabelle.bin        Tabelle für den ESP32, mit Helligkeitskorrektur (Ziel M3)
 *        ausgabe/<name>_tabelle_ohne.bin   dieselbe Tabelle ohne Korrektur (Vergleich)
 *        ausgabe/<name>_klein.png          das verkleinerte Bild (W × W), aus dem die Tabelle gerechnet
 *                                          wird; braucht der Frontend-Test (npm test) für povMathe.js
 *    - Einige Kontrollen (assert): Bedingungen, die immer gelten müssen, auch nach dem Messen von r0.
 */

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class KonverterTest {

    static final int ANZEIGE = 300;                       // Grösse der Bilder im Vergleich (Pixel)
    static final File EINGABE = new File("testbilder");   // hier liegen die Bilder
    static final File AUSGABE = new File("ausgabe");      // hierhin wird gespeichert

    @Test
    void grundwerte() {
        Grundwerte.ausgeben();
        assertEquals(0, Grundwerte.N % 2, "N muss gerade sein (Arm B: Stellung k + N/2)");
        assertEquals(0, Grundwerte.W % 2, "W muss gerade sein");
    }

    @Test
    void helligkeit() {
        Helligkeit.ausgeben();
        int aussen = Grundwerte.n - 1;
        assertEquals(1.0, Helligkeit.faktor(aussen), 1e-9, "äusserste LED behält 100 %");

        int[][][] weiss = new int[1][Grundwerte.n][3];
        for (int[] led : weiss[0]) Arrays.fill(led, 255);
        int[][][] k = Helligkeit.korrigieren(weiss);
        assertEquals(255, k[0][aussen][0]);
        assertEquals(Math.round(255 * Helligkeit.faktor(0)), k[0][0][0]);
        assertEquals(255, weiss[0][0][0], "die ursprüngliche Tabelle bleibt unverändert");
    }

    @Test
    void alleTestbilder() throws IOException {
        File[] dateien = EINGABE.listFiles((ordner, name) -> {
            String klein = name.toLowerCase();
            return klein.endsWith(".png") || klein.endsWith(".jpg") || klein.endsWith(".jpeg");
        });
        assertNotNull(dateien, "Ordner fehlt: " + EINGABE.getAbsolutePath());
        assertTrue(dateien.length > 0, "Keine Bilder in " + EINGABE.getAbsolutePath());
        Arrays.sort(dateien);      // alphabetisch: 01_..., 02_..., ...
        AUSGABE.mkdirs();

        boolean beispielGezeigt = false;
        for (File datei : dateien) {
            BufferedImage original = ImageIO.read(datei);
            if (original == null) {
                System.out.println("Übersprungen (kein lesbares Bild): " + datei.getName());
                continue;
            }
            String name = dateiname(datei);

            // Bild vorbereiten
            BufferedImage quadrat = BildVorbereitung.quadratZuschneiden(original);
            BufferedImage klein = BildVorbereitung.verkleinern(quadrat, Grundwerte.W);

            // Rechenbeispiel einmal in der Konsole zeigen
            if (!beispielGezeigt) {
                System.out.println("Rechenbeispiel mit Bild: " + datei.getName());
                beispiel(klein, 50, 10);
                beispielGezeigt = true;
            }

            // Tabelle berechnen und speichern: mit Korrektur (Ziel M3) und ohne (für den Vergleich)
            int[][][] T = Tabelle.berechnen(klein);
            Tabelle.speichern(Helligkeit.korrigieren(T), new File(AUSGABE, name + "_tabelle.bin"));
            Tabelle.speichern(T, new File(AUSGABE, name + "_tabelle_ohne.bin"));
            ImageIO.write(klein, "png", new File(AUSGABE, name + "_klein.png"));   // für den Frontend-Test
            assertEquals(Grundwerte.N * Grundwerte.n * 3, Tabelle.bytes(T).length);

            // Simulation und Vergleich
            BufferedImage sim = Simulator.zeichnen(T, ANZEIGE);
            BufferedImage vergleich = nebeneinander(name,
                    skalieren(quadrat, false), "Original (zugeschnitten)",
                    skalieren(klein, true), "Verkleinert, W = " + Grundwerte.W,
                    sim, "Simulation aus der Tabelle");
            ImageIO.write(vergleich, "png", new File(AUSGABE, name + "_vergleich.png"));

            System.out.println("Fertig: " + datei.getName() + "  ->  ausgabe/" + name + "_vergleich.png, "
                    + name + "_tabelle.bin / _tabelle_ohne.bin (je " + (Grundwerte.N * Grundwerte.n * 3) + " Bytes)");
        }
    }

    /** Rechnet für EINE LED alle Schritte und schreibt die Zwischenwerte in die Konsole. */
    static void beispiel(BufferedImage klein, int k, int i) {
        System.out.printf("=== Beispiel: Stellung k = %d, LED i = %d ===%n", k, i);
        double theta = Umrechnung.theta(k);
        double r = Umrechnung.radius(i);
        System.out.printf("Schritt 1: theta = k * dTheta = %.1f Grad,   r = r0 + i*d = %.1f mm%n", theta, r);
        double x = Umrechnung.x(r, theta);
        double y = Umrechnung.y(r, theta);
        System.out.printf("Schritt 2: x = r*cos(theta) = %.2f mm,   y = r*sin(theta) = %.2f mm%n", x, y);
        double u = Umrechnung.u(x);
        double v = Umrechnung.v(y);
        System.out.printf("Schritt 3: u = W/2 + x*s = %.2f,   v = W/2 - y*s = %.2f%n", u, v);
        Farbe.ledFarbe(klein, u, v, true);
    }

    // ========================================================================
    //  Hilfsfunktionen für die Vergleichsbilder (keine Mathematik)
    // ========================================================================

    /** Dateiname ohne Endung, z. B. "05_buchstabe_F.png" → "05_buchstabe_F". */
    static String dateiname(File f) {
        String s = f.getName();
        int punkt = s.lastIndexOf('.');
        return punkt > 0 ? s.substring(0, punkt) : s;
    }

    /** Vergrössert/verkleinert ein Bild für die Anzeige. pixelig = true zeigt die Pixel als Kästchen. */
    static BufferedImage skalieren(BufferedImage bild, boolean pixelig) {
        BufferedImage out = new BufferedImage(ANZEIGE, ANZEIGE, BufferedImage.TYPE_INT_RGB);
        Graphics2D pinsel = out.createGraphics();
        pinsel.setRenderingHint(RenderingHints.KEY_INTERPOLATION, pixelig
                ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
                : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        pinsel.drawImage(bild, 0, 0, ANZEIGE, ANZEIGE, null);
        pinsel.dispose();
        return out;
    }

    /** Setzt drei Bilder mit Titeln nebeneinander. */
    static BufferedImage nebeneinander(String name, BufferedImage a, String ta,
                                       BufferedImage b, String tb, BufferedImage c, String tc) {
        int rand = 16, kopf = 52;
        BufferedImage out = new BufferedImage(3 * ANZEIGE + 4 * rand, ANZEIGE + kopf + rand, BufferedImage.TYPE_INT_RGB);
        Graphics2D pinsel = out.createGraphics();
        pinsel.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        pinsel.setColor(Color.WHITE);
        pinsel.fillRect(0, 0, out.getWidth(), out.getHeight());
        pinsel.setColor(Color.DARK_GRAY);
        pinsel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        pinsel.drawString(name, rand, 20);
        pinsel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        BufferedImage[] bilder = {a, b, c};
        String[] titel = {ta, tb, tc};
        for (int j = 0; j < 3; j++) {
            int x = rand + j * (ANZEIGE + rand);
            pinsel.drawString(titel[j], x, 42);
            pinsel.drawImage(bilder[j], x, kopf, null);
        }
        pinsel.dispose();
        return out;
    }
}
