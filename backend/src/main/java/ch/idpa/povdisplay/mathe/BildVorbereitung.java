package ch.idpa.povdisplay.mathe;

/*
 * ============================================================================
 *  BildVorbereitung.java  –  Bild zuschneiden und verkleinern
 * ============================================================================
 *
 *  Was macht diese Datei?
 *  1. Sie schneidet aus der Mitte des Bildes ein Quadrat aus
 *     (Entscheid: immer so, man kann nicht wählen).
 *  2. Sie ersetzt durchsichtige Stellen durch Schwarz (= LED aus).
 *  3. Sie verkleinert das Quadrat auf W × W Pixel. Jedes neue Pixel ist der
 *     Mittelwert (Durchschnitt) der Fläche, die es im Original abdeckt.
 *
 *  Java-Hinweis:
 *  "BufferedImage" ist ein Bild im Speicher. Man kann einzelne Pixel lesen
 *  und schreiben. "Graphics2D" ist ein "Pinsel", mit dem man in ein Bild malt.
 */

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;

public final class BildVorbereitung {

    private BildVorbereitung() { }

    /**
     * Schneidet die Mitte des Bildes quadratisch aus und setzt durchsichtige
     * Stellen auf Schwarz.
     *
     * Formeln:  Seite a = min(B, H)
     *           x_Start = (B − a) / 2      y_Start = (H − a) / 2
     * (B = Breite, H = Höhe des Originals)
     */
    public static BufferedImage quadratZuschneiden(BufferedImage bild) {
        int breite = bild.getWidth();
        int hoehe  = bild.getHeight();

        int a      = Math.min(breite, hoehe);     // Seite des Quadrats
        int xStart = (breite - a) / 2;            // so viel links weglassen
        int yStart = (hoehe  - a) / 2;            // so viel oben weglassen

        BufferedImage ausschnitt = bild.getSubimage(xStart, yStart, a, a);
        return aufSchwarzLegen(ausschnitt);
    }

    /**
     * Durchsichtige Pixel (z. B. PNG ohne Hintergrund) werden auf schwarzen
     * Hintergrund gelegt. Halb durchsichtige Pixel werden gemischt:
     *
     *   Farbe = α · Pixelfarbe + (1 − α) · Hintergrund
     *
     * Mit Hintergrund Schwarz = (0, 0, 0) bleibt:  Farbe = α · Pixelfarbe
     * (α = 0: ganz durchsichtig, α = 1: ganz deckend)
     */
    static BufferedImage aufSchwarzLegen(BufferedImage bild) {
        BufferedImage ergebnis = new BufferedImage(bild.getWidth(), bild.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D pinsel = ergebnis.createGraphics();
        pinsel.setColor(Color.BLACK);
        pinsel.fillRect(0, 0, bild.getWidth(), bild.getHeight());   // zuerst alles schwarz
        pinsel.drawImage(bild, 0, 0, null);   // Bild darüber malen; Java mischt dabei mit α
        pinsel.dispose();
        return ergebnis;
    }

    /**
     * Verkleinert ein quadratisches Bild auf breite × breite Pixel.
     * SCALE_AREA_AVERAGING = Flächenmittel: jedes neue Pixel ist der Durchschnitt
     * aller Original-Pixel, die es abdeckt. So geht kein Detail ganz verloren.
     */
    public static BufferedImage verkleinern(BufferedImage bild, int breite) {
        Image skaliert = bild.getScaledInstance(breite, breite, Image.SCALE_AREA_AVERAGING);
        BufferedImage ergebnis = new BufferedImage(breite, breite, BufferedImage.TYPE_INT_RGB);
        Graphics2D pinsel = ergebnis.createGraphics();
        pinsel.drawImage(skaliert, 0, 0, null);
        pinsel.dispose();
        return ergebnis;
    }
}
