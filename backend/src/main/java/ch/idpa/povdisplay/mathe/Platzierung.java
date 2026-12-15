package ch.idpa.povdisplay.mathe;

/*
 * ============================================================================
 *  Platzierung.java  –  Bild spiegeln, zoomen und verschieben
 * ============================================================================
 *
 *  Was macht diese Datei?
 *  Zwischen dem Zuschneiden (BildVorbereitung.quadratZuschneiden) und dem
 *  Verkleinern (BildVorbereitung.verkleinern) wird das quadratische Bild so
 *  gelegt, wie es der Benutzer in der App unter «Position und Zoom» eingestellt hat:
 *
 *    1. spiegeln   links und rechts vertauschen (die App schickt spiegeln = true, wenn das Bild
 *                  auf dem Display seitenrichtig sein soll, weil das Display seitenverkehrt zeigt)
 *    2. zoomen     um die Bildmitte vergrössern (> 100 %) oder verkleinern (< 100 %)
 *    3. schieben   in ganzen LEDs nach links/rechts und oben/unten
 *
 *  Reihenfolge: zuerst spiegeln, dann zoomen und schieben. So bewegt sich der
 *  Inhalt in der Vorschau immer in die Richtung des Schiebereglers, auch wenn
 *  gespiegelt wird.
 *
 *  Massstab für das Schieben:
 *    Das quadratische Bild (Seite a Pixel) deckt den ganzen Bildkreis ab,
 *    also 2R mm (siehe Grundwerte). Ein Schritt = eine LED = d mm.
 *      Pixel pro mm:       p = a / (2R)
 *      Schritt in Pixeln:  dx = posX · d · p        dy = −posY · d · p
 *    (−, weil im Bild die y-Achse nach unten zeigt, «hoch» aber nach oben.)
 *
 *  Java-Hinweis:
 *  "AffineTransform" beschreibt Verschieben, Drehen und Strecken eines Bildes.
 *  Die Befehle werden rückwärts auf das Bild angewendet (der letzte zuerst).
 */

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

import static ch.idpa.povdisplay.mathe.Grundwerte.*;

public final class Platzierung {

    private Platzierung() { }

    /** Alle Angaben aus «Position und Zoom» (und «Nicht spiegeln») zusammen. */
    public record Lage(double posX, double posY, double zoomProzent, boolean spiegeln) {
        /** Standard: Mitte, 100 %, nicht gespiegelt. */
        public static final Lage MITTE = new Lage(0, 0, 100, false);

        /** true, wenn nichts verändert wird (dann kann man sich das Neuzeichnen sparen). */
        public boolean unveraendert() {
            return posX == 0 && posY == 0 && zoomProzent == 100 && !spiegeln;
        }
    }

    /** Wie unten, aber mit allen Angaben in einer «Lage». */
    public static BufferedImage platzieren(BufferedImage quadrat, Lage lage) {
        if (lage.unveraendert()) return quadrat;                     // nichts zu tun
        return platzieren(quadrat, lage.posX(), lage.posY(), lage.zoomProzent(), lage.spiegeln());
    }

    /**
     * Legt das quadratische Bild neu: spiegeln, zoomen, schieben.
     * Leere Stellen (z. B. beim Rauszoomen) werden schwarz (= LED aus).
     *
     * @param quadrat      quadratisches Bild (aus quadratZuschneiden)
     * @param posX         Verschiebung in LEDs, + = nach rechts
     * @param posY         Verschiebung in LEDs, + = nach oben
     * @param zoomProzent  100 = unverändert, 200 = doppelt so gross, 50 = halb so gross
     * @param spiegeln     true = links und rechts vertauschen
     * @return neues Bild mit gleicher Grösse
     */
    public static BufferedImage platzieren(BufferedImage quadrat, double posX, double posY,
                                           double zoomProzent, boolean spiegeln) {
        int a = quadrat.getWidth();                      // Seite des Quadrats in Pixeln
        double p = a / (2 * R);                          // Pixel pro mm:  p = a / (2R)
        double dx = posX * d * p;                        // Verschiebung nach rechts in Pixeln
        double dy = -posY * d * p;                       // Verschiebung nach unten in Pixeln (y zeigt nach unten)
        double z = zoomProzent / 100.0;                  // Zoom als Faktor

        BufferedImage ergebnis = new BufferedImage(a, a, BufferedImage.TYPE_INT_RGB);
        Graphics2D pinsel = ergebnis.createGraphics();
        pinsel.setColor(Color.BLACK);
        pinsel.fillRect(0, 0, a, a);                     // zuerst alles schwarz
        pinsel.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        // Die Befehle wirken rückwärts: zuerst (unterste Zeile) die Bildmitte in den Ursprung,
        // dann spiegeln und zoomen, dann zurück in die Mitte und verschieben.
        AffineTransform t = new AffineTransform();
        t.translate(a / 2.0 + dx, a / 2.0 + dy);         // 3. zurück in die Mitte + verschieben
        t.scale(spiegeln ? -z : z, z);                   // 2. zoomen (und bei Bedarf waagrecht spiegeln)
        t.translate(-a / 2.0, -a / 2.0);                 // 1. Bildmitte in den Ursprung
        pinsel.drawImage(quadrat, t, null);
        pinsel.dispose();
        return ergebnis;
    }
}
