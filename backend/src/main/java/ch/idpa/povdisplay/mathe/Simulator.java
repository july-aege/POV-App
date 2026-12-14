package ch.idpa.povdisplay.mathe;

/*
 * ============================================================================
 *  Simulator.java  –  Tabelle zurück in ein Bild rechnen
 * ============================================================================
 *
 *  Was macht diese Datei?
 *  Sie zeichnet ein Bild so, wie das Display es zeigen würde (vereinfacht).
 *  Für JEDES Pixel dieses Bildes wird gefragt: Welche LED i leuchtet hier,
 *  und bei welcher Stellung k? Dann bekommt das Pixel die Farbe T[k][i].
 *
 *  Das ist die Gegenrichtung zum Konverter: kartesisch → polar.
 *    Pixel (Spalte | Zeile)  →  x, y in mm  →  r und θ  →  i und k  →  Farbe
 *
 *  Vereinfachung: Jeder Punkt gehört zur NÄCHSTGELEGENEN LED und Stellung.
 *  Die Lücken zwischen den echten LEDs werden nicht gezeichnet.
 */

import java.awt.image.BufferedImage;

import static ch.idpa.povdisplay.mathe.Grundwerte.*;

public final class Simulator {

    private Simulator() { }

    /** Zeichnet die Tabelle T als Bild mit groesse × groesse Pixeln. */
    public static BufferedImage zeichnen(int[][][] T, int groesse) {
        BufferedImage sim = new BufferedImage(groesse, groesse, BufferedImage.TYPE_INT_RGB);
        // Neue Bilder sind in Java automatisch schwarz (= LED aus).

        double sG     = groesse / (2 * R);   // Massstab des Simulationsbildes (Pixel pro mm)
        double mitteG = groesse / 2.0;        // Bildmitte in Pixeln

        for (int zeile = 0; zeile < groesse; zeile++) {          // jede Zeile
            for (int spalte = 0; spalte < groesse; spalte++) {   // jede Spalte

                // ---- Pixelmitte -------------------------------------------
                double u = spalte + 0.5;
                double v = zeile  + 0.5;

                // ---- Pixel → mm  (Schritt 3 rückwärts) ---------------------
                // aus u = W/2 + x · s   wird   x = (u − W/2) / s
                // aus v = W/2 − y · s   wird   y = (W/2 − v) / s
                double x = (u - mitteG) / sG;
                double y = (mitteG - v) / sG;

                // ---- Abstand zur Achse (Pythagoras) -----------------------
                //   Formel:  r = √(x² + y²)
                double r = Math.sqrt(x * x + y * y);

                // ---- Winkel ---------------------------------------------------
                // arctan(y / x) allein liefert nur −90° bis +90° und kennt den
                // Quadranten nicht. Regel:  wenn x < 0: +180°;
                //                          ist der Winkel danach negativ: +360°.
                // Math.atan2(y, x) macht die Fallunterscheidung schon selbst und
                // liefert −180° bis +180°. Danach braucht es nur noch die +360°.
                double theta = Math.toDegrees(Math.atan2(y, x));
                if (theta < 0) {
                    theta = theta + 360;
                }

                // ---- Welche LED?  (aus r_i = r0 + i · d) -------------------
                //   Formel:  i = runden((r − r0) / d)        (ab ,5 aufrunden)
                int i = (int) Math.round((r - r0) / d);

                // ---- Welche Stellung?  (aus θ_k = k · Δθ) -------------------
                //   Formel:  k = runden(θ / Δθ) mod N
                // "mod N" (in Java: %) = Rest der Division durch N.
                // Beispiel: 359° → runden(143.6) = 144 → 144 mod 144 = 0 (360° = 0°)
                int k = (int) Math.round(theta / deltaTheta) % N;

                // ---- Farbe --------------------------------------------------
                // Randfall Nabe (i < 0) und Ecken (i > n − 1): dort gibt es keine
                // LED, das Pixel bleibt schwarz.
                if (i >= 0 && i < n) {
                    int[] c = T[k][i];
                    int rgb = (c[0] << 16) | (c[1] << 8) | c[2];   // R, G, B zu einer Zahl zusammensetzen
                    sim.setRGB(spalte, zeile, rgb);
                }
            }
        }
        return sim;
    }
}
