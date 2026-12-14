package ch.idpa.povdisplay.mathe;

/*
 * ============================================================================
 *  Farbe.java  –  Schritte 4 bis 6: Welche Farbe zeigt die LED?
 * ============================================================================
 *
 *  Was macht diese Datei?
 *  Die LED liegt bei (u | v), meistens zwischen den Mitten von 4 Pixeln.
 *  Ihre Farbe wird aus diesen 4 Pixeln gemischt: Je näher die LED an einem
 *  Pixel liegt, desto mehr zählt es (bilineare Interpolation).
 *
 *  Begriffe:
 *  - Pixel j (Spalte oder Zeile j) geht von j bis j + 1, seine Mitte liegt
 *    bei j + 0.5. j ist immer eine ganze Zahl.
 *  - Standardvorgehen: Wir messen immer ab der Pixelmitte LINKS bzw. OBERHALB
 *    der LED. Dieses Pixel heisst P00.
 *
 *    P00 = (u0   | v0  )  links oben       P10 = (u0+1 | v0  )  rechts oben
 *    P01 = (u0   | v0+1)  links unten      P11 = (u0+1 | v0+1)  rechts unten
 */

import java.awt.image.BufferedImage;

public final class Farbe {

    private Farbe() { }

    /** Farbe der LED an der Bildstelle (u | v) als {Rot, Grün, Blau}, je 0 bis 255. */
    public static int[] ledFarbe(BufferedImage bild, double u, double v) {
        return ledFarbe(bild, u, v, false);
    }

    /** Wie oben. Mit ausgabe = true werden alle Zwischenwerte in die Konsole geschrieben. */
    public static int[] ledFarbe(BufferedImage bild, double u, double v, boolean ausgabe) {

        // ---- Schritt 4a: die linke Spalte u0 und die obere Zeile v0 ---------
        // Gesucht ist die Pixelmitte links von der LED:
        // das grösste j mit  j + 0.5 ≤ u   ⇔   j ≤ u − 0.5
        // Die grösste ganze Zahl ≤ einer Zahl bekommt man durch ABRUNDEN.
        //   Formel:  u0 = abrunden(u − 0.5)      v0 = abrunden(v − 0.5)
        // Beispiel: u = 32.16 → abrunden(31.66) = 31  (Mitte 31.5 liegt links der LED)
        int u0 = (int) Math.floor(u - 0.5);      // Math.floor = abrunden
        int v0 = (int) Math.floor(v - 0.5);

        // ---- Schritt 4b: Abstand der LED zur linken bzw. oberen Mitte -------
        //   Formel:  a = u − (u0 + 0.5)      b = v − (v0 + 0.5)
        // a und b liegen immer zwischen 0 und 1 (Abstand Mitte zu Mitte = 1).
        // Beispiel: a = 32.16 − 31.5 = 0.66
        double a = u - (u0 + 0.5);
        double b = v - (v0 + 0.5);

        // ---- Schritt 5: Anteile der 4 Pixel --------------------------------
        // Um die LED legen wir ein Quadrat mit Seite 1 (Misch-Quadrat).
        // Die Pixelgrenzen teilen es in 4 Rechtecke:
        //   waagrecht: Breite 1 − a über der linken Spalte, a über der rechten
        //   senkrecht: Höhe   1 − b über der oberen Zeile,  b über der unteren
        // Anteil eines Pixels = Fläche seines Rechtecks = Breite · Höhe.
        // Die 4 Anteile ergeben zusammen immer 1.
        double w00 = (1 - a) * (1 - b);   // links oben
        double w10 = a * (1 - b);         // rechts oben
        double w01 = (1 - a) * b;         // links unten
        double w11 = a * b;               // rechts unten

        // Farben der 4 Pixel lesen
        int[] p00 = pixel(bild, u0,     v0);
        int[] p10 = pixel(bild, u0 + 1, v0);
        int[] p01 = pixel(bild, u0,     v0 + 1);
        int[] p11 = pixel(bild, u0 + 1, v0 + 1);

        // ---- Schritt 6: gewichteter Durchschnitt ----------------------------
        // Jedes Pixel trägt seine Farbe mal seinen Anteil bei. Für Rot, Grün und
        // Blau einzeln (kanal 0 = Rot, 1 = Grün, 2 = Blau).
        //   Formel:  F = w00 · P00 + w10 · P10 + w01 · P01 + w11 · P11
        // Durch 4 teilen ist nicht nötig, weil die Anteile zusammen 1 ergeben.
        int[] farbe = new int[3];
        for (int kanal = 0; kanal < 3; kanal++) {          // wiederholt für R, G, B
            double f = w00 * p00[kanal] + w10 * p10[kanal]
                     + w01 * p01[kanal] + w11 * p11[kanal];
            farbe[kanal] = (int) Math.round(f);            // auf ganze Zahl runden
        }

        if (ausgabe) {
            System.out.printf("Schritt 4: u0 = abrunden(%.2f - 0.5) = %d,   v0 = abrunden(%.2f - 0.5) = %d%n", u, u0, v, v0);
            System.out.printf("           a = %.2f - %.1f = %.2f,   b = %.2f - %.1f = %.2f%n", u, u0 + 0.5, a, v, v0 + 0.5, b);
            System.out.printf("Schritt 5: w00 = %.4f  w10 = %.4f  w01 = %.4f  w11 = %.4f  (Summe %.4f)%n",
                    w00, w10, w01, w11, w00 + w10 + w01 + w11);
            System.out.printf("           P00 = %s  P10 = %s  P01 = %s  P11 = %s%n",
                    text(p00), text(p10), text(p01), text(p11));
            System.out.printf("Schritt 6: LED-Farbe = %s%n%n", text(farbe));
        }
        return farbe;
    }

    /**
     * Liest ein Pixel als {Rot, Grün, Blau}.
     *
     * Randfall: Liegt die Spalte oder Zeile ausserhalb des Bildes, wird das
     * nächste Randpixel genommen (Sicherheitsregel):
     *   Formel:  j' = min( max(j, 0), W − 1 )
     * Mit unseren Grundwerten kommt das nie vor (Nachweis im Dokument).
     *
     * getRGB liefert die Farbe als EINE 32-Bit-Zahl:
     *   AAAAAAAA RRRRRRRR GGGGGGGG BBBBBBBB   (Alpha, Rot, Grün, Blau, je 8 Bit)
     * ">> 16" schiebt die Bits um 16 Stellen nach rechts (Rot landet hinten),
     * "& 0xFF" behält nur die letzten 8 Bit → eine Zahl von 0 bis 255.
     */
    public static int[] pixel(BufferedImage bild, int spalte, int zeile) {
        spalte = Math.min(Math.max(spalte, 0), bild.getWidth()  - 1);
        zeile  = Math.min(Math.max(zeile,  0), bild.getHeight() - 1);

        int rgb   = bild.getRGB(spalte, zeile);
        int rot   = (rgb >> 16) & 0xFF;
        int gruen = (rgb >> 8)  & 0xFF;
        int blau  =  rgb        & 0xFF;
        return new int[]{rot, gruen, blau};
    }

    /** Macht aus {R, G, B} einen lesbaren Text, z. B. "(87, 143, 78)". */
    static String text(int[] c) {
        return "(" + c[0] + ", " + c[1] + ", " + c[2] + ")";
    }
}
