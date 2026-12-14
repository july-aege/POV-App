package ch.idpa.povdisplay.mathe;

/*
 * ============================================================================
 *  Umrechnung.java  –  Schritte 1 bis 3: Wo liegt die LED im Bild?
 * ============================================================================
 *
 *  Was macht diese Datei?
 *  Für eine Stellung k und eine LED i wird berechnet, über welcher Stelle
 *  (u | v) im verkleinerten Bild die LED gerade liegt.
 *
 *    Schritt 1:  (k, i)  →  Winkel θ und Abstand r        (Polarkoordinaten)
 *    Schritt 2:  (θ, r)  →  x und y in mm                 (kartesisch, ab Achse)
 *    Schritt 3:  (x, y)  →  u und v in Pixeln             (Bild, ab Ecke oben links)
 *
 *  Java-Hinweis:
 *  "import static ch.idpa.povdisplay.mathe.Grundwerte.*" erlaubt, n, d, r0, W, s usw. direkt zu
 *  schreiben statt Grundwerte.n, Grundwerte.d, ...
 */

import static ch.idpa.povdisplay.mathe.Grundwerte.*;

public final class Umrechnung {

    private Umrechnung() { }

    // ---- Schritt 1: Polarkoordinaten -------------------------------------

    /** Winkel des Arms bei Stellung k, in Grad.   Formel:  θ_k = k · Δθ
     *  (gezählt ab der x-Achse, gegen den Uhrzeigersinn) */
    public static double theta(int k) {
        return k * deltaTheta;
    }

    /** Abstand von LED i zur Achse, in mm.        Formel:  r_i = r0 + i · d */
    public static double radius(int i) {
        return r0 + i * d;
    }

    // ---- Schritt 2: Polar → kartesisch -----------------------------------
    //  Ursprung = Achse, x zeigt nach rechts, y nach oben, Einheit mm.
    //  Im rechtwinkligen Dreieck ist r die Hypotenuse, x die Ankathete und
    //  y die Gegenkathete des Winkels θ.

    /** Formel:  x = r · cos θ */
    public static double x(double r, double thetaGrad) {
        // Java rechnet cos und sin im Bogenmass, darum zuerst Grad → Bogenmass
        return r * Math.cos(Math.toRadians(thetaGrad));
    }

    /** Formel:  y = r · sin θ */
    public static double y(double r, double thetaGrad) {
        return r * Math.sin(Math.toRadians(thetaGrad));
    }

    // ---- Schritt 3: kartesisch → Bild ------------------------------------
    //  Ursprung = Ecke oben links, u zählt nach rechts, v nach unten, Einheit Pixel.
    //  Drei Anpassungen:
    //    · s     mm in Pixel umrechnen (Massstab)
    //    + W/2   von der Bildmitte zur Ecke verschieben
    //    − y     y zeigt nach oben, v nach unten (spiegeln)

    /** Formel:  u = W/2 + x · s */
    public static double u(double x) {
        return W / 2.0 + x * s;
    }

    /** Formel:  v = W/2 − y · s */
    public static double v(double y) {
        return W / 2.0 - y * s;
    }
}
